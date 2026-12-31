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
    private static int activeScroll = 0;
    private static int catalogScroll = 0;
    private static boolean showNearbyOnly = false;
    private static String searchText = "";
    private static String newProfileText = "";

    private EditBox searchBox;
    private EditBox profileBox;
    private List<String> catalogResults = List.of();

    public MobTrackScreen() { super(Component.literal("DianaLite Mob Tracker")); }

    private Button invisibleBtn(int x, int y, int w, int h, Runnable action) {
        Button b = Button.builder(Component.empty(), btn -> action.run()).bounds(x, y, w, h).build();
        b.setAlpha(0.0f);
        return b;
    }

    private void refreshCatalog() {
        if (showNearbyOnly) {
            catalogResults = MobTracker.scanNearbyMobNames(Minecraft.getInstance());
        } else {
            String q = searchText.trim().toLowerCase(Locale.ROOT);
            List<String> starts = new ArrayList<>(), contains = new ArrayList<>();
            for (String m : MobTrackConfig.getAllMobs()) {
                String l = m.toLowerCase(Locale.ROOT);
                if (q.isEmpty() || l.startsWith(q)) starts.add(m);
                else if (l.contains(q)) contains.add(m);
            }
            starts.addAll(contains);
            catalogResults = starts;
        }
    }

    private void addMobToActive(String mobName) {
        List<MobTrackConfig.TrackedMob> list = MobTrackConfig.getActiveList();
        for (MobTrackConfig.TrackedMob m : list) {
            if (m.name.equalsIgnoreCase(mobName)) return;
        }
        list.add(new MobTrackConfig.TrackedMob(mobName, true, false, list.size()));
        MobTrackConfig.save();
    }

    @Override
    protected void init() {
        clearWidgets();
        refreshCatalog();
        int pw = Math.min(470, this.width - 14), ph = Math.min(276, this.height - 14);
        int px = (this.width - pw) / 2, py = (this.height - ph) / 2;

        addRenderableWidget(invisibleBtn(px + pw - 96, py + 5, 42, 16, () -> { MobTrackConfig.enabled = !MobTrackConfig.enabled; MobTrackConfig.save(); }));
        addRenderableWidget(invisibleBtn(px + pw - 50, py + 5, 42, 16, this::onClose));

        int tx = px + 8;
        for (String pn : new ArrayList<>(MobTrackConfig.PROFILES.keySet())) {
            int tw = this.font.width(pn) + 12;
            if (tx + tw > px + pw - 125) break;
            final String chosen = pn;
            addRenderableWidget(invisibleBtn(tx, py + 27, tw, 15, () -> { MobTrackConfig.activeProfile = chosen; activeScroll = 0; MobTrackConfig.save(); init(); }));
            tx += tw + 4;
        }

        profileBox = new EditBox(this.font, px + pw - 118, py + 29, 64, 12, Component.literal("New"));
        profileBox.setMaxLength(16);
        profileBox.setBordered(false);
        profileBox.setValue(newProfileText);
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
        int rows = Math.max(4, (ph - 72) / 22);
        if (activeScroll > Math.max(0, activeList.size() - rows)) activeScroll = Math.max(0, activeList.size() - rows);
        int lx = px + 8, lw = (pw / 2) - 4;
        for (int i = 0; i < rows && activeScroll + i < activeList.size(); i++) {
            final MobTrackConfig.TrackedMob tm = activeList.get(activeScroll + i);
            int ry = py + 62 + i * 22;
            addRenderableWidget(invisibleBtn(lx + lw - 102, ry + 3, 14, 14, () -> { tm.colorIdx = (tm.colorIdx + 1) % MobTrackConfig.PALETTE.length; MobTrackConfig.save(); }));
            addRenderableWidget(invisibleBtn(lx + lw - 85, ry + 3, 42, 14, () -> { tm.boxGlow = !tm.boxGlow; MobTrackConfig.save(); }));
            addRenderableWidget(invisibleBtn(lx + lw - 40, ry + 3, 24, 14, () -> { tm.tracer = !tm.tracer; MobTrackConfig.save(); }));
            addRenderableWidget(invisibleBtn(lx + lw - 14, ry + 3, 12, 14, () -> { activeList.remove(tm); MobTrackConfig.save(); init(); }));
        }
        addRenderableWidget(invisibleBtn(lx + lw - 34, py + 47, 14, 12, () -> { if (activeScroll > 0) { activeScroll--; init(); } }));
        addRenderableWidget(invisibleBtn(lx + lw - 18, py + 47, 14, 12, () -> { if (activeScroll + rows < activeList.size()) { activeScroll++; init(); } }));

        int rx = px + (pw / 2) + 10, rw = pw - (pw / 2) - 18;
        searchBox = new EditBox(this.font, rx + 4, py + 64, rw - 64, 12, Component.literal("Search Mobs"));
        searchBox.setMaxLength(32);
        searchBox.setBordered(false);
        searchBox.setValue(searchText);
        searchBox.setResponder(q -> { if (!q.equals(searchText)) { searchText = q; catalogScroll = 0; showNearbyOnly = false; init(); searchBox.setFocused(true); } });
        addRenderableWidget(searchBox);
        addRenderableWidget(invisibleBtn(rx + rw - 54, py + 61, 52, 15, () -> { showNearbyOnly = !showNearbyOnly; catalogScroll = 0; init(); }));

        int catRows = Math.max(3, (ph - 96) / 18);
        if (catalogScroll > Math.max(0, catalogResults.size() - catRows)) catalogScroll = Math.max(0, catalogResults.size() - catRows);
        for (int i = 0; i < catRows && catalogScroll + i < catalogResults.size(); i++) {
            final String mobName = catalogResults.get(catalogScroll + i);
            int cy = py + 82 + i * 18;
            addRenderableWidget(invisibleBtn(rx + rw - 32, cy + 1, 30, 14, () -> { addMobToActive(mobName); init(); }));
        }
        addRenderableWidget(invisibleBtn(rx + rw - 34, py + 47, 14, 12, () -> { if (catalogScroll > 0) { catalogScroll--; init(); } }));
        addRenderableWidget(invisibleBtn(rx + rw - 18, py + 47, 14, 12, () -> { if (catalogScroll + catRows < catalogResults.size()) { catalogScroll++; init(); } }));


    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        int pw = Math.min(470, this.width - 14), ph = Math.min(276, this.height - 14);
        int px = (this.width - pw) / 2, py = (this.height - ph) / 2;
        g.fill(px, py, px + pw, py + ph, 0xF00D1017);
        g.fill(px, py + 23, px + pw, py + 24, 0x22FFFFFF);
        g.text(this.font, "§d§lDianaLite Mob Tracker §8(/dltrack)", px + 10, py + 8, 0xFFFFFFFF, true);
        g.fill(px + pw - 96, py + 5, px + pw - 54, py + 20, MobTrackConfig.enabled ? 0x3322C55E : 0x33FF5555);
        g.centeredText(this.font, MobTrackConfig.enabled ? "§aON" : "§cOFF", px + pw - 75, py + 9, 0xFFFFFFFF);
        g.fill(px + pw - 50, py + 5, px + pw - 8, py + 20, 0x26FF80DF);
        g.centeredText(this.font, "§7Close", px + pw - 29, py + 9, 0xFFFFFFFF);

        int tx = px + 8;
        for (String pn : MobTrackConfig.PROFILES.keySet()) {
            int tw = this.font.width(pn) + 12;
            if (tx + tw > px + pw - 125) break;
            boolean sel = pn.equals(MobTrackConfig.activeProfile);
            g.fill(tx, py + 27, tx + tw, py + 42, sel ? 0x33FF80DF : 0xFF181D2A);
            g.centeredText(this.font, (sel ? "§d§l" : "§7") + pn, tx + tw / 2, py + 31, 0xFFFFFFFF);
            tx += tw + 4;
        }
        g.fill(px + pw - 120, py + 27, px + pw - 53, py + 42, 0xFF181D2A);
        g.fill(px + pw - 50, py + 27, px + pw - 28, py + 42, 0x2622C55E);
        g.centeredText(this.font, "§a+", px + pw - 39, py + 31, 0xFFFFFFFF);
        g.fill(px + pw - 25, py + 27, px + pw - 8, py + 42, 0x26FF5555);
        g.centeredText(this.font, "§c×", px + pw - 16, py + 31, 0xFFFFFFFF);

        int lx = px + 8, lw = (pw / 2) - 4;
        g.text(this.font, "§f§lProfile: §d" + MobTrackConfig.activeProfile, lx, py + 49, 0xFFFFFFFF, false);
        g.fill(lx + lw - 34, py + 47, lx + lw - 20, py + 59, 0xFF181D2A); g.centeredText(this.font, "§7▲", lx + lw - 27, py + 49, 0xFFFFFFFF);
        g.fill(lx + lw - 18, py + 47, lx + lw - 4, py + 59, 0xFF181D2A); g.centeredText(this.font, "§7▼", lx + lw - 11, py + 49, 0xFFFFFFFF);

        List<MobTrackConfig.TrackedMob> activeList = MobTrackConfig.getActiveList();
        int rows = Math.max(4, (ph - 72) / 22);
        for (int i = 0; i < rows && activeScroll + i < activeList.size(); i++) {
            MobTrackConfig.TrackedMob tm = activeList.get(activeScroll + i);
            int ry = py + 62 + i * 22;
            g.fill(lx, ry, lx + lw, ry + 20, 0xFF131824);
            String label = tm.name.length() > 16 ? tm.name.substring(0, 15) + "…" : tm.name;
            g.text(this.font, "§f" + label, lx + 5, ry + 6, 0xFFFFFFFF, false);
            g.fill(lx + lw - 102, ry + 3, lx + lw - 88, ry + 17, 0xFF000000 | tm.rgb());
            g.fill(lx + lw - 85, ry + 3, lx + lw - 43, ry + 17, tm.boxGlow ? 0xFF22C55E : 0xFF2A3244);
            g.centeredText(this.font, tm.boxGlow ? "§fBox+Glow" : "§7Box+Glow", lx + lw - 64, ry + 6, 0xFFFFFFFF);
            g.fill(lx + lw - 40, ry + 3, lx + lw - 16, ry + 17, tm.tracer ? 0xFF0284C7 : 0xFF2A3244);
            g.centeredText(this.font, tm.tracer ? "§fLine" : "§7Line", lx + lw - 28, ry + 6, 0xFFFFFFFF);
            g.centeredText(this.font, "§c×", lx + lw - 8, ry + 6, 0xFFFFFFFF);
        }

        int rx = px + (pw / 2) + 10, rw = pw - (pw / 2) - 18;
        g.text(this.font, showNearbyOnly ? "§a§lNearby SkyBlock Mobs" : "§f§lAll NEU Mobs (" + catalogResults.size() + ")", rx, py + 49, 0xFFFFFFFF, false);
        g.fill(rx + rw - 34, py + 47, rx + rw - 20, py + 59, 0xFF181D2A); g.centeredText(this.font, "§7▲", rx + rw - 27, py + 49, 0xFFFFFFFF);
        g.fill(rx + rw - 18, py + 47, rx + rw - 4, py + 59, 0xFF181D2A); g.centeredText(this.font, "§7▼", rx + rw - 11, py + 49, 0xFFFFFFFF);
        g.fill(rx, py + 61, rx + rw - 58, py + 76, 0xFF181D2A);
        g.fill(rx + rw - 54, py + 61, rx + rw - 2, py + 76, showNearbyOnly ? 0x3322C55E : 0x26FF80DF);
        g.centeredText(this.font, showNearbyOnly ? "§aAll Mobs" : "§dNearby", rx + rw - 28, py + 65, 0xFFFFFFFF);

        int catRows = Math.max(3, (ph - 96) / 18);
        for (int i = 0; i < catRows && catalogScroll + i < catalogResults.size(); i++) {
            String mobName = catalogResults.get(catalogScroll + i);
            int cy = py + 82 + i * 18;
            g.fill(rx, cy, rx + rw, cy + 16, 0xFF131824);
            String shortM = mobName.length() > 24 ? mobName.substring(0, 23) + "…" : mobName;
            g.text(this.font, "§7" + shortM, rx + 5, cy + 4, 0xFFFFFFFF, false);
            g.fill(rx + rw - 32, cy + 1, rx + rw - 2, cy + 15, 0x2622C55E);
            g.centeredText(this.font, "§a+ Add", rx + rw - 17, cy + 4, 0xFFFFFFFF);
        }
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        int pw = Math.min(470, this.width - 14), ph = Math.min(276, this.height - 14);
        int px = (this.width - pw) / 2, py = (this.height - ph) / 2;
        g.fill(px, py, px + pw, py + ph, 0xF00D1017);
        g.fill(px, py + 23, px + pw, py + 24, 0x22FFFFFF);
        g.text(this.font, "§d§lDianaLite Mob Tracker §8(/dltrack)", px + 10, py + 8, 0xFFFFFFFF, true);
        g.fill(px + pw - 96, py + 5, px + pw - 54, py + 20, MobTrackConfig.enabled ? 0x3322C55E : 0x33FF5555);
        g.centeredText(this.font, MobTrackConfig.enabled ? "§aON" : "§cOFF", px + pw - 75, py + 9, 0xFFFFFFFF);
        g.fill(px + pw - 50, py + 5, px + pw - 8, py + 20, 0x26FF80DF);
        g.centeredText(this.font, "§7Close", px + pw - 29, py + 9, 0xFFFFFFFF);

        int tx = px + 8;
        for (String pn : MobTrackConfig.PROFILES.keySet()) {
            int tw = this.font.width(pn) + 12;
            if (tx + tw > px + pw - 125) break;
            boolean sel = pn.equals(MobTrackConfig.activeProfile);
            g.fill(tx, py + 27, tx + tw, py + 42, sel ? 0x33FF80DF : 0xFF181D2A);
            g.centeredText(this.font, (sel ? "§d§l" : "§7") + pn, tx + tw / 2, py + 31, 0xFFFFFFFF);
            tx += tw + 4;
        }
        g.fill(px + pw - 120, py + 27, px + pw - 53, py + 42, 0xFF181D2A);
        g.fill(px + pw - 50, py + 27, px + pw - 28, py + 42, 0x2622C55E);
        g.centeredText(this.font, "§a+", px + pw - 39, py + 31, 0xFFFFFFFF);
        g.fill(px + pw - 25, py + 27, px + pw - 8, py + 42, 0x26FF5555);
        g.centeredText(this.font, "§c×", px + pw - 16, py + 31, 0xFFFFFFFF);

        int lx = px + 8, lw = (pw / 2) - 4;
        g.text(this.font, "§f§lProfile: §d" + MobTrackConfig.activeProfile, lx, py + 49, 0xFFFFFFFF, false);
        g.fill(lx + lw - 34, py + 47, lx + lw - 20, py + 59, 0xFF181D2A); g.centeredText(this.font, "§7▲", lx + lw - 27, py + 49, 0xFFFFFFFF);
        g.fill(lx + lw - 18, py + 47, lx + lw - 4, py + 59, 0xFF181D2A); g.centeredText(this.font, "§7▼", lx + lw - 11, py + 49, 0xFFFFFFFF);

        List<MobTrackConfig.TrackedMob> activeList = MobTrackConfig.getActiveList();
        int rows = Math.max(4, (ph - 72) / 22);
        for (int i = 0; i < rows && activeScroll + i < activeList.size(); i++) {
            MobTrackConfig.TrackedMob tm = activeList.get(activeScroll + i);
            int ry = py + 62 + i * 22;
            g.fill(lx, ry, lx + lw, ry + 20, 0xFF131824);
            String label = tm.name.length() > 16 ? tm.name.substring(0, 15) + "…" : tm.name;
            g.text(this.font, "§f" + label, lx + 5, ry + 6, 0xFFFFFFFF, false);
            g.fill(lx + lw - 102, ry + 3, lx + lw - 88, ry + 17, 0xFF000000 | tm.rgb());
            g.fill(lx + lw - 85, ry + 3, lx + lw - 43, ry + 17, tm.boxGlow ? 0xFF22C55E : 0xFF2A3244);
            g.centeredText(this.font, tm.boxGlow ? "§fBox+Glow" : "§7Box+Glow", lx + lw - 64, ry + 6, 0xFFFFFFFF);
            g.fill(lx + lw - 40, ry + 3, lx + lw - 16, ry + 17, tm.tracer ? 0xFF0284C7 : 0xFF2A3244);
            g.centeredText(this.font, tm.tracer ? "§fLine" : "§7Line", lx + lw - 28, ry + 6, 0xFFFFFFFF);
            g.centeredText(this.font, "§c×", lx + lw - 8, ry + 6, 0xFFFFFFFF);
        }

        int rx = px + (pw / 2) + 10, rw = pw - (pw / 2) - 18;
        g.text(this.font, showNearbyOnly ? "§a§lNearby SkyBlock Mobs" : "§f§lAll NEU Mobs (" + catalogResults.size() + ")", rx, py + 49, 0xFFFFFFFF, false);
        g.fill(rx + rw - 34, py + 47, rx + rw - 20, py + 59, 0xFF181D2A); g.centeredText(this.font, "§7▲", rx + rw - 27, py + 49, 0xFFFFFFFF);
        g.fill(rx + rw - 18, py + 47, rx + rw - 4, py + 59, 0xFF181D2A); g.centeredText(this.font, "§7▼", rx + rw - 11, py + 49, 0xFFFFFFFF);
        g.fill(rx, py + 61, rx + rw - 58, py + 76, 0xFF181D2A);
        g.fill(rx + rw - 54, py + 61, rx + rw - 2, py + 76, showNearbyOnly ? 0x3322C55E : 0x26FF80DF);
        g.centeredText(this.font, showNearbyOnly ? "§aAll Mobs" : "§dNearby", rx + rw - 28, py + 65, 0xFFFFFFFF);

        int catRows = Math.max(3, (ph - 96) / 18);
        for (int i = 0; i < catRows && catalogScroll + i < catalogResults.size(); i++) {
            String mobName = catalogResults.get(catalogScroll + i);
            int cy = py + 82 + i * 18;
            g.fill(rx, cy, rx + rw, cy + 16, 0xFF131824);
            String shortM = mobName.length() > 24 ? mobName.substring(0, 23) + "…" : mobName;
            g.text(this.font, "§7" + shortM, rx + 5, cy + 4, 0xFFFFFFFF, false);
            g.fill(rx + rw - 32, cy + 1, rx + rw - 2, cy + 15, 0x2622C55E);
            g.centeredText(this.font, "§a+ Add", rx + rw - 17, cy + 4, 0xFFFFFFFF);
        }
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
