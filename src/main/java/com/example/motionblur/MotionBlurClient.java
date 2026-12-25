package com.example.motionblur;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class MotionBlurClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Config.load();
        KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("motionblur", "main"));
        KeyMapping toggle = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.motionblur.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, cat));
        KeyMapping menu = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.motionblur.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, cat));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (toggle.consumeClick()) {
                Config.enabled = !Config.enabled;
                Config.save();
                Blur.reset();
                if (mc.player != null) mc.player.displayClientMessage(
                        Component.literal("Motion blur: " + (Config.enabled ? "ON" : "OFF")), true);
            }
            while (menu.consumeClick()) mc.setScreen(new OptionsScreen());
        });
    }
}
