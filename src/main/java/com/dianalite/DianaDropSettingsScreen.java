package com.dianalite;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class DianaDropSettingsScreen extends Screen {
    private final Screen parent;

    public DianaDropSettingsScreen(Screen parent) {
        super(Component.literal("Drop Announcer Settings"));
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
        int colW = 165;
        int h = 18;
        int gap = 20;
        int leftX = cx - colW - 4;
        int rightX = cx + 4;
        int startY = 28;

        // Left Column (High-Tier / Mythic Drops)
        addToggle(leftX, startY, colW, h, "Chimera", () -> DianaConfig.announceChimera, v -> DianaConfig.announceChimera = v);
        addToggle("Looting VII", () -> DianaConfig.announceLooting7, v -> DianaConfig.announceLooting7 = v);
        addToggle(leftX, startY + gap, colW, h, "Daedalus Stick", () -> DianaConfig.announceDaedalusStick, v -> DianaConfig.announceDaedalusStick = v);
        addToggle(leftX, startY + gap * 2, colW, h, "Minos Relic", () -> DianaConfig.announceMinosRelic, v -> DianaConfig.announceMinosRelic = v);
        addToggle(leftX, startY + gap * 3, colW, h, "Manti-core", () -> DianaConfig.announceManticore, v -> DianaConfig.announceManticore = v);
        addToggle(leftX, startY + gap * 4, colW, h, "Fated Stinger", () -> DianaConfig.announceFatedStinger, v -> DianaConfig.announceFatedStinger = v);
        addToggle(leftX, startY + gap * 5, colW, h, "Shimmering Wool", () -> DianaConfig.announceShimmeringWool, v -> DianaConfig.announceShimmeringWool = v);
        addToggle(leftX, startY + gap * 6, colW, h, "Brain Food", () -> DianaConfig.announceBrainFood, v -> DianaConfig.announceBrainFood = v);
        addToggle(leftX, startY + gap * 7, colW, h, "Mythological Dye", () -> DianaConfig.announceMythologicalDye, v -> DianaConfig.announceMythologicalDye = v);

        // Right Column (Pet Items, Weapons & Misc Drops)
        addToggle(rightX, startY, colW, h, "Dwarf Shelmet", () -> DianaConfig.announceShelmet, v -> DianaConfig.announceShelmet = v);
        addToggle(rightX, startY + gap, colW, h, "Tiger Plushie", () -> DianaConfig.announcePlushie, v -> DianaConfig.announcePlushie = v);
        addToggle(rightX, startY + gap * 2, colW, h, "Antique Remedies", () -> DianaConfig.announceRemedies, v -> DianaConfig.announceRemedies = v);
        addToggle(rightX, startY + gap * 3, colW, h, "Crown of Greed", () -> DianaConfig.announceCrownOfGreed, v -> DianaConfig.announceCrownOfGreed = v);
        addToggle(rightX, startY + gap * 4, colW, h, "Washed Souvenir", () -> DianaConfig.announceSouvenir, v -> DianaConfig.announceSouvenir = v);
        addToggle(rightX, startY + gap * 5, colW, h, "Cretan Urn", () -> DianaConfig.announceCretanUrn, v -> DianaConfig.announceCretanUrn = v);
        addToggle(rightX, startY + gap * 6, colW, h, "Hilt Revelations", () -> DianaConfig.announceHilt, v -> DianaConfig.announceHilt = v);
        addToggle(rightX, startY + gap * 7, colW, h, "Myth the Fish", () -> DianaConfig.announceMythTheFish, v -> DianaConfig.announceMythTheFish = v);

        addRenderableWidget(Button.builder(Component.literal("Back"), btn -> {
            if (this.minecraft != null) this.minecraft.gui.setScreen(this.parent);
        }).bounds(cx - 50, startY + gap * 8 + 6, 100, h).build());
    }

    private Component toggleText(String label, boolean state) {
        return Component.literal(label + ": " + (state ? "§aON" : "§cOFF"));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(this.font, "§6§lDrop Announcer Settings (All 16 Drops)", this.width / 2, 10, 0xFFFFFFFF);
    }
}
