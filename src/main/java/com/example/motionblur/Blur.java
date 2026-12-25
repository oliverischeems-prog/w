package com.example.motionblur;

import com.mojang.blaze3d.opengl.GlTexture;
import net.minecraft.client.Minecraft;
import java.nio.ByteBuffer;
import static org.lwjgl.opengl.GL33.*;

/** Plain OpenGL, with every changed state restored so Minecraft's state cache stays correct. */
public final class Blur {
    private static int program, vao, readFbo, drawFbo, width, height, weightLoc;
    private static int[] tex;
    private static boolean fresh = true;
    private static long last;

    public static void reset() { fresh = true; }

    public static void apply() {
        Minecraft mc = Minecraft.getInstance();
        if (!Config.enabled || mc.level == null) { fresh = true; return; }
        var target = mc.getMainRenderTarget();
        int main = ((GlTexture) target.getColorTexture()).glId();

        int oldProgram = glGetInteger(GL_CURRENT_PROGRAM), oldVao = glGetInteger(GL_VERTEX_ARRAY_BINDING);
        int oldRead = glGetInteger(GL_READ_FRAMEBUFFER_BINDING), oldDraw = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        int oldActive = glGetInteger(GL_ACTIVE_TEXTURE);
        int[] oldTex = new int[2], oldSampler = new int[2], view = new int[4], mask = new int[4];
        for (int i = 0; i < 2; i++) {
            glActiveTexture(GL_TEXTURE0 + i);
            oldTex[i] = glGetInteger(GL_TEXTURE_BINDING_2D);
            oldSampler[i] = glGetInteger(GL_SAMPLER_BINDING);
            glBindSampler(i, 0);
        }
        glGetIntegerv(GL_VIEWPORT, view);
        glGetIntegerv(GL_COLOR_WRITEMASK, mask);
        int[] caps = {GL_BLEND, GL_DEPTH_TEST, GL_SCISSOR_TEST, GL_CULL_FACE};
        boolean[] was = new boolean[caps.length];
        for (int i = 0; i < caps.length; i++) { was[i] = glIsEnabled(caps[i]); glDisable(caps[i]); }
        glColorMask(true, true, true, true);

        if (program == 0) init();
        if (width != target.width || height != target.height) resize(target.width, target.height);
        glViewport(0, 0, width, height);

        long now = System.nanoTime();
        float frames = Math.min((now - last) / (1e9f / 60f), 10f);
        last = now;

        float s = Config.strength / 100f;
        float weight = switch (Config.style) {
            case 1 -> s * 0.65f;                                   // one previous frame, short trail
            case 2 -> (float) Math.pow(s * 0.9f, frames);          // same trail length at any FPS
            default -> s * 0.92f;                                  // accumulated frames, long trail
        };
        if (fresh) { weight = 0; fresh = false; }

        // tex[1] = mix(current, tex[0])
        attach(GL_DRAW_FRAMEBUFFER, drawFbo, tex[1]);
        glUseProgram(program);
        glUniform1f(weightLoc, weight);
        glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_2D, main);
        glActiveTexture(GL_TEXTURE1); glBindTexture(GL_TEXTURE_2D, tex[0]);
        glBindVertexArray(vao);
        glDrawArrays(GL_TRIANGLES, 0, 3);

        if (Config.style == 1) copy(main, tex[0]);                 // remember the unblurred frame
        copy(tex[1], main);                                        // show the blurred one
        if (Config.style != 1) { int t = tex[0]; tex[0] = tex[1]; tex[1] = t; }

        for (int i = 0; i < 2; i++) {
            glActiveTexture(GL_TEXTURE0 + i);
            glBindTexture(GL_TEXTURE_2D, oldTex[i]);
            glBindSampler(i, oldSampler[i]);
        }
        glActiveTexture(oldActive);
        glUseProgram(oldProgram);
        glBindVertexArray(oldVao);
        glBindFramebuffer(GL_READ_FRAMEBUFFER, oldRead);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, oldDraw);
        glViewport(view[0], view[1], view[2], view[3]);
        glColorMask(mask[0] != 0, mask[1] != 0, mask[2] != 0, mask[3] != 0);
        for (int i = 0; i < caps.length; i++) if (was[i]) glEnable(caps[i]);
    }

    private static void attach(int point, int fbo, int texture) {
        glBindFramebuffer(point, fbo);
        glFramebufferTexture2D(point, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, texture, 0);
    }

    private static void copy(int from, int to) {
        attach(GL_READ_FRAMEBUFFER, readFbo, from);
        attach(GL_DRAW_FRAMEBUFFER, drawFbo, to);
        glBlitFramebuffer(0, 0, width, height, 0, 0, width, height, GL_COLOR_BUFFER_BIT, GL_NEAREST);
    }

    private static void resize(int w, int h) {
        width = w; height = h; fresh = true;
        if (tex != null) glDeleteTextures(tex);
        tex = new int[]{glGenTextures(), glGenTextures()};
        int unpack = glGetInteger(GL_PIXEL_UNPACK_BUFFER_BINDING);
        glBindBuffer(GL_PIXEL_UNPACK_BUFFER, 0);
        glActiveTexture(GL_TEXTURE0);
        for (int t : tex) {
            glBindTexture(GL_TEXTURE_2D, t);
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA16F, w, h, 0, GL_RGBA, GL_FLOAT, (ByteBuffer) null);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        }
        glBindBuffer(GL_PIXEL_UNPACK_BUFFER, unpack);
    }

    private static void init() {
        program = glCreateProgram();
        glAttachShader(program, shader(GL_VERTEX_SHADER, """
            #version 150
            void main() {
                vec2 p = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2);
                gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0);
            }
            """));
        glAttachShader(program, shader(GL_FRAGMENT_SHADER, """
            #version 150
            uniform sampler2D now;
            uniform sampler2D old;
            uniform float weight;
            out vec4 color;
            void main() {
                ivec2 p = ivec2(gl_FragCoord.xy);
                color = mix(texelFetch(now, p, 0), texelFetch(old, p, 0), weight);
            }
            """));
        glLinkProgram(program);
        if (glGetProgrami(program, GL_LINK_STATUS) == 0) throw new IllegalStateException(glGetProgramInfoLog(program));
        glUseProgram(program);
        glUniform1i(glGetUniformLocation(program, "now"), 0);
        glUniform1i(glGetUniformLocation(program, "old"), 1);
        weightLoc = glGetUniformLocation(program, "weight");
        vao = glGenVertexArrays();
        readFbo = glGenFramebuffers();
        drawFbo = glGenFramebuffers();
    }

    private static int shader(int type, String source) {
        int id = glCreateShader(type);
        glShaderSource(id, source);
        glCompileShader(id);
        if (glGetShaderi(id, GL_COMPILE_STATUS) == 0) throw new IllegalStateException(glGetShaderInfoLog(id));
        return id;
    }
}
