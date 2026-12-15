package com.dianalite;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class DianaSettingsScreen extends Screen {
    public DianaSettingsScreen() { super(Component.literal("DianaLite")); }

    @Override
    protected void init() {
        int cx = this.width / 2, cy = this.height / 2;
        addRenderableWidget(Button.builder(Component.literal("§6§lDiana"), btn -> {
            if (this.minecraft != null) this.minecraft.gui.setScreen(new DianaRitualSettingsScreen(this));
        }).bounds(cx - 90, cy - 30, 180, 24).build());
        addRenderableWidget(Button.builder(Component.literal("§a§lSafari"), btn -> {
            if (this.minecraft != null) this.minecraft.gui.setScreen(new DianaSafariSettingsScreen(this));
        }).bounds(cx - 90, cy + 2, 180, 24).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), btn -> this.onClose())
                .bounds(cx - 50, cy + 40, 100, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(this.font, "§6§lDianaLite", this.width / 2, this.height / 2 - 54, 0xFFFFFFFF);
    }
}
