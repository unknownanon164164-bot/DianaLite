package com.dianalite;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class DianaPartySettingsScreen extends Screen {
    private final Screen parent;

    public DianaPartySettingsScreen(Screen parent) {
        super(Component.literal("Party Commands Settings"));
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
        int w = 240;
        int h = 18;
        int gap = 21;
        int y = 30;

        addToggle(cx - w / 2, y, w, h, "Party Management (!w, !transfer, !allinv)", () -> DianaConfig.pcManagement, v -> DianaConfig.pcManagement = v);
        y += gap;
        addToggle(cx - w / 2, y, w, h, "Session Stats (!stats, !burrows, !playtime, !mf)", () -> DianaConfig.pcStats, v -> DianaConfig.pcStats = v);
        y += gap;
        addToggle(cx - w / 2, y, w, h, "Mob Counts (!inq, !king, !manti, !sphinx, LS)", () -> DianaConfig.pcMobs, v -> DianaConfig.pcMobs = v);
        y += gap;
        addToggle(cx - w / 2, y, w, h, "Drop Counts (!chim, !stick, !relic, !core, !wool)", () -> DianaConfig.pcDrops, v -> DianaConfig.pcDrops = v);
        y += gap;
        addToggle(cx - w / 2, y, w, h, "Since Trackers (!since <item/mob>)", () -> DianaConfig.pcSince, v -> DianaConfig.pcSince = v);
        y += gap;
        addToggle(cx - w / 2, y, w, h, "Utility & Fun (!time, !tps, !carrot, !help)", () -> DianaConfig.pcUtility, v -> DianaConfig.pcUtility = v);
        y += gap + 8;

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
        graphics.centeredText(this.font, "§6§lDianaLite — Party Commands", this.width / 2, 12, 0xFFFFFFFF);
        graphics.centeredText(this.font, "§7Admin: !block <name> | !unblock <name>", this.width / 2, this.height - 16, 0xFFAAAAAA);
    }
}
