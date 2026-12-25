package com.example.motionblur;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class OptionsScreen extends Screen {
    public OptionsScreen() { super(Component.literal("Motion Blur")); }

    @Override
    protected void init() {
        int x = width / 2 - 100, y = height / 2 - 40;
        addRenderableWidget(Button.builder(onText(), b -> {
            Config.enabled = !Config.enabled;
            Blur.reset();
            b.setMessage(onText());
        }).bounds(x, y, 200, 20).build());
        addRenderableWidget(Button.builder(styleText(), b -> {
            Config.style = (Config.style + 1) % Config.STYLES.length;
            Blur.reset();
            b.setMessage(styleText());
        }).bounds(x, y + 24, 200, 20).build());
        addRenderableWidget(new AbstractSliderButton(x, y + 48, 200, 20,
                Component.literal("Strength: " + Config.strength), (Config.strength - 1) / 99.0) {
            @Override protected void updateMessage() { setMessage(Component.literal("Strength: " + Config.strength)); }
            @Override protected void applyValue() { Config.strength = 1 + (int) Math.round(value * 99); }
        });
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(x, y + 80, 200, 20).build());
    }

    private Component onText() { return Component.literal("Motion blur: " + (Config.enabled ? "ON" : "OFF")); }
    private Component styleText() { return Component.literal("Style: " + Config.STYLES[Config.style]); }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        g.drawCenteredString(font, title, width / 2, height / 2 - 60, 0xFFFFFFFF);
    }

    @Override
    public void removed() { Config.save(); }

    @Override
    public boolean isPauseScreen() { return false; }
}
