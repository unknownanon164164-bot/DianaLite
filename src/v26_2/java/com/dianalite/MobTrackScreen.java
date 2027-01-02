package com.dianalite;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.*;

public class MobTrackScreen extends Screen {
    public static boolean openNextTick = false;
    private static int activeScroll = 0, catalogScroll = 0;
    private static boolean showNearbyOnly = false;
    private static String searchText = "", newProfileText = "";

    private EditBox searchBox, profileBox;
    private List<String> catalogResults = List.of();

    public MobTrackScreen() { super(Component.literal("DianaLite Mob Tracker")); }

    private Button invisibleBtn(int x, int y, int w, int h, Runnable action) {
        Button b = Button.builder(Component.empty(), btn -> action.run()).bounds(x, y, w, h).build();
        b.setAlpha(0.0f); return b;
    }

    private void refreshCatalog() {
        if (showNearbyOnly) { catalogResults = MobTracker.scanNearbyMobNames(Minecraft.getInstance()); return; }
        String q = searchText.trim().toLowerCase(Locale.ROOT);
        List<String> starts = new ArrayList<>(), contains = new ArrayList<>();
        for (String m : MobTrackConfig.getAllMobs()) {
            String l = m.toLowerCase(Locale.ROOT);
            if (q.isEmpty() || l.startsWith(q)) starts.add(m);
            else if (l.contains(q)) contains.add(m);
        }
        starts.addAll(contains); catalogResults = starts;
    }

    private void addMobToActive(String mobName) {
        List<MobTrackConfig.TrackedMob> list = MobTrackConfig.getActiveList();
        for (MobTrackConfig.TrackedMob m : list) if (m.name.equalsIgnoreCase(mobName)) return;
        list.add(new MobTrackConfig.TrackedMob(mobName, true, false, false, list.size()));
        MobTrackConfig.save();
    }
    @Override
    protected void init() {
        clearWidgets(); refreshCatalog();
        int pw = Math.min(480, this.width - 14), ph = Math.min(278, this.height - 14);
        int px = (this.width - pw) / 2, py = (this.height - ph) / 2;

        addRenderableWidget(invisibleBtn(px + pw - 96, py + 5, 42, 16, () -> { MobTrackConfig.enabled = !MobTrackConfig.enabled; MobTrackConfig.save(); }));
        addRenderableWidget(invisibleBtn(px + pw - 50, py + 5, 42, 16, this::onClose));

        int tx = px + 8;
        for (String pn : new ArrayList<>(MobTrackConfig.PROFILES.keySet())) {
            int tw = this.font.width(pn) + 12;
            if (tx + tw > px + pw - 134) break;
            final String chosen = pn;
            addRenderableWidget(invisibleBtn(tx, py + 27, tw, 15, () -> { MobTrackConfig.activeProfile = chosen; activeScroll = 0; MobTrackConfig.save(); init(); }));
            tx += tw + 4;
        }

        profileBox = new EditBox(this.font, px + pw - 126, py + 29, 72, 12, Component.literal("New"));
        profileBox.setMaxLength(16); profileBox.setBordered(false); profileBox.setValue(newProfileText);
        profileBox.setResponder(s -> newProfileText = s);
        addRenderableWidget(profileBox);
        addRenderableWidget(invisibleBtn(px + pw - 50, py + 27, 22, 15, () -> {
            String name = newProfileText.trim();
            if (!name.isEmpty()) { MobTrackConfig.PROFILES.computeIfAbsent(name, k -> new ArrayList<>()); MobTrackConfig.activeProfile = name; newProfileText = ""; activeScroll = 0; MobTrackConfig.save(); init(); }
        }));
        addRenderableWidget(invisibleBtn(px + pw - 25, py + 27, 17, 15, () -> {
            if (MobTrackConfig.PROFILES.size() > 1) { MobTrackConfig.PROFILES.remove(MobTrackConfig.activeProfile); MobTrackConfig.activeProfile = MobTrackConfig.PROFILES.keySet().iterator().next(); activeScroll = 0; MobTrackConfig.save(); init(); }
        }));

        List<MobTrackConfig.TrackedMob> activeList = MobTrackConfig.getActiveList();
        int rows = Math.max(4, (ph - 72) / 22), lx = px + 10, lw = (int) (pw * 0.54) - 14;
        if (activeScroll > Math.max(0, activeList.size() - rows)) activeScroll = Math.max(0, activeList.size() - rows);
        for (int i = 0; i < rows && activeScroll + i < activeList.size(); i++) {
            final MobTrackConfig.TrackedMob tm = activeList.get(activeScroll + i);
            int ry = py + 63 + i * 22;
            addRenderableWidget(invisibleBtn(lx + lw - 114, ry + 3, 12, 14, () -> { tm.colorIdx = (tm.colorIdx + 1) % MobTrackConfig.PALETTE.length; MobTrackConfig.save(); }));
            addRenderableWidget(invisibleBtn(lx + lw - 100, ry + 3, 24, 14, () -> { tm.boxGlow = !tm.boxGlow; MobTrackConfig.save(); }));
            addRenderableWidget(invisibleBtn(lx + lw - 74, ry + 3, 24, 14, () -> { tm.tracer = !tm.tracer; MobTrackConfig.save(); }));
            addRenderableWidget(invisibleBtn(lx + lw - 48, ry + 3, 32, 14, () -> { tm.alert = !tm.alert; MobTrackConfig.save(); }));
            addRenderableWidget(invisibleBtn(lx + lw - 14, ry + 3, 12, 14, () -> { activeList.remove(tm); MobTrackConfig.save(); init(); }));
        }

        int rx = lx + lw + 12, rw = pw - (rx - px) - 10;
        searchBox = new EditBox(this.font, rx + 5, py + 65, rw - 64, 12, Component.literal("Search Mobs"));
        searchBox.setMaxLength(32); searchBox.setBordered(false); searchBox.setValue(searchText);
        searchBox.setResponder(q -> { if (!q.equals(searchText)) { searchText = q; catalogScroll = 0; showNearbyOnly = false; init(); searchBox.setFocused(true); } });
        addRenderableWidget(searchBox);
        addRenderableWidget(invisibleBtn(rx + rw - 54, py + 62, 52, 15, () -> { showNearbyOnly = !showNearbyOnly; catalogScroll = 0; init(); }));

        int catRows = Math.max(3, (ph - 98) / 18);
        if (catalogScroll > Math.max(0, catalogResults.size() - catRows)) catalogScroll = Math.max(0, catalogResults.size() - catRows);
        for (int i = 0; i < catRows && catalogScroll + i < catalogResults.size(); i++) {
            final String mobName = catalogResults.get(catalogScroll + i);
            int cy = py + 83 + i * 18;
            addRenderableWidget(invisibleBtn(rx + rw - 32, cy + 1, 30, 14, () -> { addMobToActive(mobName); init(); }));
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        int pw = Math.min(480, this.width - 14), ph = Math.min(278, this.height - 14), px = (this.width - pw) / 2;
        int splitX = px + (int) (pw * 0.54) + 2;
        if (mx < splitX) {
            int rows = Math.max(4, (ph - 72) / 22), maxS = Math.max(0, MobTrackConfig.getActiveList().size() - rows);
            if (sy < 0 && activeScroll < maxS) { activeScroll++; init(); return true; }
            if (sy > 0 && activeScroll > 0) { activeScroll--; init(); return true; }
        } else {
            int catRows = Math.max(3, (ph - 98) / 18), maxS = Math.max(0, catalogResults.size() - catRows);
            if (sy < 0 && catalogScroll < maxS) { catalogScroll++; init(); return true; }
            if (sy > 0 && catalogScroll > 0) { catalogScroll--; init(); return true; }
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }
    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        int pw = Math.min(480, this.width - 14), ph = Math.min(278, this.height - 14), px = (this.width - pw) / 2, py = (this.height - ph) / 2;
        g.fill(px - 1, py - 1, px + pw + 1, py + ph + 1, 0x33FFFFFF);
        g.fill(px, py, px + pw, py + ph, 0xF20D1017);
        g.fill(px, py + 23, px + pw, py + 24, 0x22FFFFFF);
        g.text(this.font, "§d§lDianaLite Mob Tracker §8(/dltrack)", px + 10, py + 8, 0xFFFFFFFF, true);
        g.fill(px + pw - 96, py + 5, px + pw - 54, py + 20, MobTrackConfig.enabled ? 0x3322C55E : 0x33FF5555);
        g.centeredText(this.font, MobTrackConfig.enabled ? "§aON" : "§cOFF", px + pw - 75, py + 9, 0xFFFFFFFF);
        g.fill(px + pw - 50, py + 5, px + pw - 8, py + 20, 0x26FF80DF);
        g.centeredText(this.font, "§7Close", px + pw - 29, py + 9, 0xFFFFFFFF);

        int tx = px + 8;
        for (String pn : MobTrackConfig.PROFILES.keySet()) {
            int tw = this.font.width(pn) + 12; if (tx + tw > px + pw - 134) break;
            boolean sel = pn.equals(MobTrackConfig.activeProfile);
            g.fill(tx, py + 27, tx + tw, py + 42, sel ? 0x40FF80DF : 0xFF161B26);
            g.centeredText(this.font, (sel ? "§d§l" : "§7") + pn, tx + tw / 2, py + 31, 0xFFFFFFFF);
            tx += tw + 4;
        }
        g.fill(px + pw - 128, py + 27, px + pw - 53, py + 42, 0xFF161B26);
        if (newProfileText.isEmpty() && (profileBox == null || !profileBox.isFocused())) g.text(this.font, "§8New profile...", px + pw - 124, py + 31, 0xFFFFFFFF, false);
        g.fill(px + pw - 50, py + 27, px + pw - 28, py + 42, 0x2622C55E); g.centeredText(this.font, "§a+", px + pw - 39, py + 31, 0xFFFFFFFF);
        g.fill(px + pw - 25, py + 27, px + pw - 8, py + 42, 0x26FF5555); g.centeredText(this.font, "§c×", px + pw - 16, py + 31, 0xFFFFFFFF);

        int lx = px + 10, lw = (int) (pw * 0.54) - 14, rx = lx + lw + 12, rw = pw - (rx - px) - 10;
        g.fill(lx - 3, py + 45, lx + lw + 3, py + ph - 7, 0x10FFFFFF);
        g.fill(rx - 3, py + 45, rx + rw + 3, py + ph - 7, 0x10FFFFFF);

        List<MobTrackConfig.TrackedMob> activeList = MobTrackConfig.getActiveList();
        g.text(this.font, "§f§lTracked §8(" + activeList.size() + ")", lx + 2, py + 49, 0xFFFFFFFF, false);
        g.text(this.font, "§8Scroll wheel", lx + lw - 56, py + 49, 0xFFFFFFFF, false);
        String hoverTip = null;
        int rows = Math.max(4, (ph - 72) / 22);
        if (activeList.isEmpty()) g.text(this.font, "§8Click '+ Add' on the right to track mobs", lx + 6, py + 72, 0xFFFFFFFF, false);
        for (int i = 0; i < rows && activeScroll + i < activeList.size(); i++) {
            MobTrackConfig.TrackedMob tm = activeList.get(activeScroll + i); int ry = py + 63 + i * 22;
            boolean hov = mx >= lx && mx < lx + lw && my >= ry && my < ry + 20;
            g.fill(lx, ry, lx + lw, ry + 20, hov ? 0xFF1A2130 : 0xFF131824);
            g.text(this.font, "§f" + this.font.plainSubstrByWidth(tm.name, lw - 122), lx + 5, ry + 6, 0xFFFFFFFF, false);
            if (hov && mx < lx + lw - 116) hoverTip = tm.name;
            g.fill(lx + lw - 114, ry + 3, lx + lw - 102, ry + 17, 0xFF000000 | tm.rgb());
            g.fill(lx + lw - 100, ry + 3, lx + lw - 76, ry + 17, tm.boxGlow ? 0xFF22C55E : 0xFF232A3B); g.centeredText(this.font, tm.boxGlow ? "§fBox" : "§7Box", lx + lw - 88, ry + 6, 0xFFFFFFFF);
            g.fill(lx + lw - 74, ry + 3, lx + lw - 50, ry + 17, tm.tracer ? 0xFF0284C7 : 0xFF232A3B); g.centeredText(this.font, tm.tracer ? "§fLine" : "§7Line", lx + lw - 62, ry + 6, 0xFFFFFFFF);
            g.fill(lx + lw - 48, ry + 3, lx + lw - 16, ry + 17, tm.alert ? 0xFFD97706 : 0xFF232A3B); g.centeredText(this.font, tm.alert ? "§fAlert" : "§7Alert", lx + lw - 32, ry + 6, 0xFFFFFFFF);
            g.centeredText(this.font, "§c×", lx + lw - 8, ry + 6, 0xFFFFFFFF);
        }

        g.text(this.font, showNearbyOnly ? "§a§lNearby Mobs" : "§f§lCatalog §8(" + catalogResults.size() + ")", rx + 2, py + 49, 0xFFFFFFFF, false);
        g.fill(rx, py + 62, rx + rw - 58, py + 77, 0xFF161B26);
        if (searchText.isEmpty() && (searchBox == null || !searchBox.isFocused())) g.text(this.font, "§8Search mobs...", rx + 5, py + 66, 0xFFFFFFFF, false);
        g.fill(rx + rw - 54, py + 62, rx + rw - 2, py + 77, showNearbyOnly ? 0x3322C55E : 0x26FF80DF);
        g.centeredText(this.font, showNearbyOnly ? "§aAll Mobs" : "§dNearby", rx + rw - 28, py + 66, 0xFFFFFFFF);

        int catRows = Math.max(3, (ph - 98) / 18);
        for (int i = 0; i < catRows && catalogScroll + i < catalogResults.size(); i++) {
            String mobName = catalogResults.get(catalogScroll + i); int cy = py + 83 + i * 18;
            boolean hov = mx >= rx && mx < rx + rw && my >= cy && my < cy + 16;
            g.fill(rx, cy, rx + rw, cy + 16, hov ? 0xFF1A2130 : 0xFF131824);
            g.text(this.font, "§7" + this.font.plainSubstrByWidth(mobName, rw - 40), rx + 5, cy + 4, 0xFFFFFFFF, false);
            if (hov && mx < rx + rw - 34) hoverTip = mobName;
            g.fill(rx + rw - 32, cy + 1, rx + rw - 2, cy + 15, 0x2622C55E); g.centeredText(this.font, "§a+ Add", rx + rw - 17, cy + 4, 0xFFFFFFFF);
        }
        super.extractRenderState(g, mx, my, delta);
        if (hoverTip != null) { int tw = this.font.width(hoverTip) + 10, tx2 = Math.min(this.width - tw - 4, mx + 8), ty2 = Math.max(4, my - 14); g.fill(tx2, ty2, tx2 + tw, ty2 + 14, 0xEE090B10); g.text(this.font, hoverTip, tx2 + 5, ty2 + 3, 0xFFFFFFFF, false); }
    }

    @Override public boolean isPauseScreen() { return false; }
}
