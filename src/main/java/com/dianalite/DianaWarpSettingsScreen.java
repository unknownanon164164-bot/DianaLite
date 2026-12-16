package com.dianalite;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class DianaWarpSettingsScreen extends Screen {
    private final Screen parent;
    public DianaWarpSettingsScreen(Screen parent) { super(Component.literal("Hub Warp Settings")); this.parent = parent; }

    private void addToggle(int x, int y, int w, int h, String label, BooleanSupplier g, Consumer<Boolean> s) {
        addRenderableWidget(Button.builder(Component.literal(label + ": " + (g.getAsBoolean() ? "§aON" : "§cOFF")), btn -> {
            boolean next = !g.getAsBoolean(); s.accept(next);
            btn.setMessage(Component.literal(label + ": " + (next ? "§aON" : "§cOFF")));
            DianaConfig.save();
        }).bounds(x, y, w, h).build());
    }

    @Override
    protected void init() {
        int cx = this.width / 2, y = 32, w = 220, h = 18, gap = 21;
        addToggle(cx - 110, y, w, h, "/warp hub (Hub)", () -> DianaConfig.warpHub, v -> DianaConfig.warpHub = v); y += gap;
        addToggle(cx - 110, y, w, h, "/warp castle (Castle)", () -> DianaConfig.warpCastle, v -> DianaConfig.warpCastle = v); y += gap;
        addToggle(cx - 110, y, w, h, "/warp museum (Museum)", () -> DianaConfig.warpMuseum, v -> DianaConfig.warpMuseum = v); y += gap;
        addToggle(cx - 110, y, w, h, "/warp wizard (Wizard Tower)", () -> DianaConfig.warpWizard, v -> DianaConfig.warpWizard = v); y += gap;
        addToggle(cx - 110, y, w, h, "/warp crypt (Crypts)", () -> DianaConfig.warpCrypt, v -> DianaConfig.warpCrypt = v); y += gap;
        addToggle(cx - 110, y, w, h, "/warp da (Dark Auction)", () -> DianaConfig.warpDa, v -> DianaConfig.warpDa = v); y += gap + 4;
        addRenderableWidget(Button.builder(Component.literal("Back"), btn -> { if (this.minecraft != null) this.minecraft.gui.setScreen(this.parent); }).bounds(cx - 50, y, 100, h).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(this.font, "§6§lDianaLite — Hub Warps", this.width / 2, 14, 0xFFFFFFFF);
    }
}
