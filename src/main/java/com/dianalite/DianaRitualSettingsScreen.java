package com.dianalite;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class DianaRitualSettingsScreen extends Screen {
    private final Screen parent;
    public DianaRitualSettingsScreen(Screen parent) { super(Component.literal("Diana Settings")); this.parent = parent; }

    private void addToggle(int x, int y, int w, int h, String label, BooleanSupplier g, Consumer<Boolean> s) {
        addRenderableWidget(Button.builder(Component.literal(label + ": " + (g.getAsBoolean() ? "§aON" : "§cOFF")), btn -> {
            boolean next = !g.getAsBoolean(); s.accept(next);
            btn.setMessage(Component.literal(label + ": " + (next ? "§aON" : "§cOFF")));
            DianaConfig.save();
        }).bounds(x, y, w, h).build());
    }

    @Override
    protected void init() {
        int cx = this.width / 2, y = 14, w = 220, h = 14, gap = 16;
        addToggle(cx - 110, y, 148, h, "Chat Waypoints", () -> DianaConfig.chatWaypoints, v -> DianaConfig.chatWaypoints = v);
        addRenderableWidget(Button.builder(Component.literal("§eWarps..."), btn -> { if (this.minecraft != null) this.minecraft.gui.setScreen(new DianaWarpSettingsScreen(this)); }).bounds(cx + 42, y, 68, h).build()); y += gap;
        addToggle(cx - 110, y, w, h, "Rare Mob Waypoints", () -> DianaConfig.rareMobWaypoints, v -> DianaConfig.rareMobWaypoints = v); y += gap;
        addToggle(cx - 110, y, w, h, "Hide Players Near Rare Mobs", () -> DianaConfig.hidePlayersNearRareMobs, v -> DianaConfig.hidePlayersNearRareMobs = v); y += gap;
        addToggle(cx - 110, y, w, h, "Lootshare Message", () -> DianaConfig.lootshareMessage, v -> DianaConfig.lootshareMessage = v); y += gap;
        addToggle(cx - 110, y, w, h, "Kill Time Message", () -> DianaConfig.killTimeMode > 0, v -> DianaConfig.killTimeMode = v ? 1 : 0); y += gap;
        addToggle(cx - 110, y, w, h, "Lootshare Party Overlay", () -> DianaConfig.lootshareOverlay, v -> DianaConfig.lootshareOverlay = v); y += gap;
        addToggle(cx - 110, y, w, h, "Profit & Coins/Hr HUD", () -> DianaConfig.profitOverlay, v -> DianaConfig.profitOverlay = v); y += gap;
        addToggle(cx - 110, y, w, h, "Sphinx Solver", () -> DianaConfig.sphinxSolver, v -> DianaConfig.sphinxSolver = v); y += gap;
        addToggle(cx - 110, y, 148, h, "Drop Announcer", () -> DianaConfig.dropAnnouncer, v -> DianaConfig.dropAnnouncer = v);
        addRenderableWidget(Button.builder(Component.literal("§eAdvanced..."), btn -> { if (this.minecraft != null) this.minecraft.gui.setScreen(new DianaDropSettingsScreen(this)); }).bounds(cx + 42, y, 68, h).build()); y += gap;
        addToggle(cx - 110, y, 148, h, "Party Commands", () -> DianaConfig.partyCommands, v -> DianaConfig.partyCommands = v);
        addRenderableWidget(Button.builder(Component.literal("§eAdvanced..."), btn -> { if (this.minecraft != null) this.minecraft.gui.setScreen(new DianaPartySettingsScreen(this)); }).bounds(cx + 42, y, 68, h).build()); y += gap + 2;
        addRenderableWidget(Button.builder(Component.literal("X -10"), btn -> { DianaConfig.hudX = Math.max(0, DianaConfig.hudX - 10); DianaConfig.save(); }).bounds(cx - 110, y, 52, h).build());
        addRenderableWidget(Button.builder(Component.literal("X +10"), btn -> { DianaConfig.hudX += 10; DianaConfig.save(); }).bounds(cx - 54, y, 52, h).build());
        addRenderableWidget(Button.builder(Component.literal("Y -10"), btn -> { DianaConfig.hudY = Math.max(0, DianaConfig.hudY - 10); DianaConfig.save(); }).bounds(cx + 2, y, 52, h).build());
        addRenderableWidget(Button.builder(Component.literal("Y +10"), btn -> { DianaConfig.hudY += 10; DianaConfig.save(); }).bounds(cx + 58, y, 52, h).build()); y += gap + 2;
        addRenderableWidget(Button.builder(Component.literal("Back"), btn -> { if (this.minecraft != null) this.minecraft.gui.setScreen(this.parent); }).bounds(cx - 50, y, 100, h).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(this.font, "§6§lDianaLite — Diana", this.width / 2, 10, 0xFFFFFFFF);
        int x = DianaConfig.hudX, y = DianaConfig.hudY;
        graphics.text(this.font, "§6§lLootshare: §eMinos Inquisitor", x, y, 0xFFFFFFFF, true);
        graphics.text(this.font, "§6§lProfit: §e88.5M §7(§a21.1M/hr§7)", x, y + 48, 0xFFFFFFFF, true);
    }
}
