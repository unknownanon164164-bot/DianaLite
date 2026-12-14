package com.dianalite;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class DianaSettingsScreen extends Screen {
    public DianaSettingsScreen() {
        super(Component.literal("DianaLite Settings"));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int y = 26;
        int w = 220;
        int h = 17;
        int gap = 19;

        addRenderableWidget(Button.builder(toggleText("Chat Waypoints", DianaConfig.chatWaypoints), btn -> {
            DianaConfig.chatWaypoints = !DianaConfig.chatWaypoints;
            btn.setMessage(toggleText("Chat Waypoints", DianaConfig.chatWaypoints));
            DianaConfig.save();
        }).bounds(cx - w / 2, y, w, h).build());
        y += gap;

        addRenderableWidget(Button.builder(toggleText("Rare Mob Waypoints", DianaConfig.rareMobWaypoints), btn -> {
            DianaConfig.rareMobWaypoints = !DianaConfig.rareMobWaypoints;
            btn.setMessage(toggleText("Rare Mob Waypoints", DianaConfig.rareMobWaypoints));
            DianaConfig.save();
        }).bounds(cx - w / 2, y, w, h).build());
        y += gap;

        addRenderableWidget(Button.builder(toggleText("Lootshare Message", DianaConfig.lootshareMessage), btn -> {
            DianaConfig.lootshareMessage = !DianaConfig.lootshareMessage;
            btn.setMessage(toggleText("Lootshare Message", DianaConfig.lootshareMessage));
            DianaConfig.save();
        }).bounds(cx - w / 2, y, w, h).build());
        y += gap;

        addRenderableWidget(Button.builder(toggleText("Lootshare Party Overlay", DianaConfig.lootshareOverlay), btn -> {
            DianaConfig.lootshareOverlay = !DianaConfig.lootshareOverlay;
            btn.setMessage(toggleText("Lootshare Party Overlay", DianaConfig.lootshareOverlay));
            DianaConfig.save();
        }).bounds(cx - w / 2, y, w, h).build());
        y += gap;

        addRenderableWidget(Button.builder(toggleText("Sphinx Solver", DianaConfig.sphinxSolver), btn -> {
            DianaConfig.sphinxSolver = !DianaConfig.sphinxSolver;
            btn.setMessage(toggleText("Sphinx Solver", DianaConfig.sphinxSolver));
            DianaConfig.save();
        }).bounds(cx - w / 2, y, w, h).build());
        y += gap;

        addRenderableWidget(Button.builder(Component.literal("§aCritter Safari Settings..."), btn -> {
            if (this.minecraft != null) this.minecraft.gui.setScreen(new DianaSafariSettingsScreen(this));
        }).bounds(cx - w / 2, y, w, h).build());
        y += gap;

        addRenderableWidget(Button.builder(toggleText("Drop Announcer", DianaConfig.dropAnnouncer), btn -> {
            DianaConfig.dropAnnouncer = !DianaConfig.dropAnnouncer;
            btn.setMessage(toggleText("Drop Announcer", DianaConfig.dropAnnouncer));
            DianaConfig.save();
        }).bounds(cx - w / 2, y, 148, h).build());

        addRenderableWidget(Button.builder(Component.literal("§eAdvanced..."), btn -> {
            if (this.minecraft != null) this.minecraft.gui.setScreen(new DianaDropSettingsScreen(this));
        }).bounds(cx - w / 2 + 152, y, 68, h).build());
        y += gap;

        addRenderableWidget(Button.builder(toggleText("Party Commands", DianaConfig.partyCommands), btn -> {
            DianaConfig.partyCommands = !DianaConfig.partyCommands;
            btn.setMessage(toggleText("Party Commands", DianaConfig.partyCommands));
            DianaConfig.save();
        }).bounds(cx - w / 2, y, 148, h).build());

        addRenderableWidget(Button.builder(Component.literal("§eAdvanced..."), btn -> {
            if (this.minecraft != null) this.minecraft.gui.setScreen(new DianaPartySettingsScreen(this));
        }).bounds(cx - w / 2 + 152, y, 68, h).build());
        y += gap + 3;

        int smallW = 52;
        addRenderableWidget(Button.builder(Component.literal("X -10"), btn -> { DianaConfig.hudX = Math.max(0, DianaConfig.hudX - 10); DianaConfig.save(); }).bounds(cx - 110, y, smallW, h).build());
        addRenderableWidget(Button.builder(Component.literal("X +10"), btn -> { DianaConfig.hudX += 10; DianaConfig.save(); }).bounds(cx - 54, y, smallW, h).build());
        addRenderableWidget(Button.builder(Component.literal("Y -10"), btn -> { DianaConfig.hudY = Math.max(0, DianaConfig.hudY - 10); DianaConfig.save(); }).bounds(cx + 2, y, smallW, h).build());
        addRenderableWidget(Button.builder(Component.literal("Y +10"), btn -> { DianaConfig.hudY += 10; DianaConfig.save(); }).bounds(cx + 58, y, smallW, h).build());
        y += gap + 3;

        addRenderableWidget(Button.builder(Component.literal("Done"), btn -> this.onClose()).bounds(cx - 50, y, 100, h).build());
    }

    private Component toggleText(String label, boolean state) {
        return Component.literal(label + ": " + (state ? "§aON" : "§cOFF"));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(this.font, "§6§lDianaLite Settings", this.width / 2, 10, 0xFFFFFFFF);
        graphics.centeredText(this.font, "§7Overlay Pos: X=" + DianaConfig.hudX + ", Y=" + DianaConfig.hudY, this.width / 2, this.height - 14, 0xFFAAAAAA);

        int x = DianaConfig.hudX, y = DianaConfig.hudY;
        graphics.text(this.font, "§6§lLootshare: §eMinos Inquisitor", x, y, 0xFFFFFFFF, true);
        graphics.text(this.font, "§7Spawner: §fPlayerName", x, y + 11, 0xFFFFFFFF, true);
        graphics.text(this.font, "§aReady (1): §8- §aYou", x, y + 22, 0xFFFFFFFF, true);
    }
}
