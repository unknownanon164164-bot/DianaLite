package com.dianalite;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class DianaSafariSettingsScreen extends Screen {
    private final Screen parent;

    public DianaSafariSettingsScreen(Screen parent) {
        super(Component.literal("Critter Safari Settings"));
        this.parent = parent;
    }

    private void addToggle(int x, int y, int w, int h, String label, BooleanSupplier getter, Consumer<Boolean> setter) {
        addRenderableWidget(Button.builder(toggleText(label, getter.getAsBoolean()), btn -> {
            boolean next = !getter.getAsBoolean();
            setter.accept(next);
            btn.setMessage(toggleText(label, next));
            DianaConfig.save();
        }).bounds(x, y, w, h).build());
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int w = 220;
        int h = 16;
        int gap = 18;
        int y = 26;

        addToggle(cx - w / 2, y, w, h, "Hideonfloor Highlight", () -> DianaConfig.hideonfloorHighlight, v -> DianaConfig.hideonfloorHighlight = v);
        y += gap;
        addToggle(cx - w / 2, y, w, h, "Duplico Finder", () -> DianaConfig.duplicoFinder, v -> DianaConfig.duplicoFinder = v);
        y += gap;
        addToggle(cx - w / 2, y, w, h, "Sparkling Critter Alert", () -> DianaConfig.sparklingCritterAlert, v -> DianaConfig.sparklingCritterAlert = v);
        y += gap;
        addToggle(cx - w / 2, y, w, h, "Safari Floor Drop Highlight", () -> DianaConfig.safariDropHighlight, v -> DianaConfig.safariDropHighlight = v);
        addToggle(cx - w / 2, y, w, h, "Hideonwall Highlight", () -> DianaConfig.hideonwallHighlight, v -> DianaConfig.hideonwallHighlight = v);
        y += gap;
        addToggle(cx - w / 2, y, w, h, "Hideyho Finder", () -> DianaConfig.hideyhoFinder, v -> DianaConfig.hideyhoFinder = v);
        y += gap;
        addToggle(cx - w / 2, y, w, h, "Bloodbat Highlight", () -> DianaConfig.bloodbatHighlight, v -> DianaConfig.bloodbatHighlight = v);
        y += gap + 6;

        addRenderableWidget(Button.builder(Component.literal("Back"), btn -> {
            if (this.minecraft != null) this.minecraft.gui.setScreen(this.parent);
        }).bounds(cx - 50, y, 100, h).build());
    }

    private Component toggleText(String label, boolean state) {
        return Component.literal(label + ": " + (state ? "§aON" : "§cOFF"));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(this.font, "§6§lDianaLite — Critter Safari", this.width / 2, 14, 0xFFFFFFFF);
    }
}
