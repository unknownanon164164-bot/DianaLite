package com.dianalite;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class DianaSettingsScreen extends Screen {
    private record Entry(String cat, String name, String desc, BooleanSupplier get, Consumer<Boolean> set) {}
    private static final String[] CATS = {"Diana", "Warps", "Drops", "Party", "Safari"};
    private static String activeCat = "Diana";
    private static int page = 0;
    private static boolean movingHud = false, dragging = false;
    private static int dragOffX = 0, dragOffY = 0;
    private EditBox searchBox;
    private String lastQuery = "";

    public DianaSettingsScreen() { super(Component.literal("DianaLite")); }

    private List<Entry> allEntries() {
        List<Entry> l = new ArrayList<>();
        l.add(new Entry("Diana", "Chat Waypoints", "Waypoints from party/guild coords", () -> DianaConfig.chatWaypoints, v -> DianaConfig.chatWaypoints = v));
        l.add(new Entry("Diana", "Rare Mob Waypoints", "Highlight & ping shared rare mobs", () -> DianaConfig.rareMobWaypoints, v -> DianaConfig.rareMobWaypoints = v));
        l.add(new Entry("Diana", "Hide Players Near Mobs", "Hide players within 6m of rare mobs", () -> DianaConfig.hidePlayersNearRareMobs, v -> DianaConfig.hidePlayersNearRareMobs = v));
        l.add(new Entry("Diana", "Lootshare Message", "Auto-send LS Secured on mob hit", () -> DianaConfig.lootshareMessage, v -> DianaConfig.lootshareMessage = v));
        l.add(new Entry("Diana", "Kill Time Message", "Show seconds to kill spawned mob", () -> DianaConfig.killTimeMessage, v -> DianaConfig.killTimeMessage = v));
        l.add(new Entry("Diana", "Lootshare Overlay", "Party lootshare ready checklist", () -> DianaConfig.lootshareOverlay, v -> DianaConfig.lootshareOverlay = v));
        l.add(new Entry("Diana", "Profit & Coins/Hr HUD", "Live session profit & coins/hr", () -> DianaConfig.profitOverlay, v -> DianaConfig.profitOverlay = v));
        l.add(new Entry("Diana", "Sphinx Solver", "Highlight & answer Sphinx riddles", () -> DianaConfig.sphinxSolver, v -> DianaConfig.sphinxSolver = v));
        l.add(new Entry("Diana", "Drop Announcer", "Announce selected drops in /pc", () -> DianaConfig.dropAnnouncer, v -> DianaConfig.dropAnnouncer = v));
        l.add(new Entry("Diana", "Party Commands", "Enable !stats, !profit, !since, !w", () -> DianaConfig.partyCommands, v -> DianaConfig.partyCommands = v));
        l.add(new Entry("Warps", "/warp hub (Hub)", "Allow Hub spawn warp", () -> DianaConfig.warpHub, v -> DianaConfig.warpHub = v));
        l.add(new Entry("Warps", "/warp castle (Castle)", "Allow Castle warp", () -> DianaConfig.warpCastle, v -> DianaConfig.warpCastle = v));
        l.add(new Entry("Warps", "/warp museum (Museum)", "Allow Museum warp", () -> DianaConfig.warpMuseum, v -> DianaConfig.warpMuseum = v));
        l.add(new Entry("Warps", "/warp wizard (Wizard)", "Allow Wizard Tower warp", () -> DianaConfig.warpWizard, v -> DianaConfig.warpWizard = v));
        l.add(new Entry("Warps", "/warp crypt (Crypts)", "Allow Crypts warp", () -> DianaConfig.warpCrypt, v -> DianaConfig.warpCrypt = v));
        l.add(new Entry("Warps", "/warp da (Dark Auction)", "Allow Dark Auction warp", () -> DianaConfig.warpDa, v -> DianaConfig.warpDa = v));
        l.add(new Entry("Drops", "Chimera", "Announce Chimera books", () -> DianaConfig.announceChimera, v -> DianaConfig.announceChimera = v));
        l.add(new Entry("Drops", "Looting VII", "Announce Looting VII books", () -> DianaConfig.announceLooting7, v -> DianaConfig.announceLooting7 = v));
        l.add(new Entry("Drops", "Daedalus Stick", "Announce Daedalus Sticks", () -> DianaConfig.announceDaedalusStick, v -> DianaConfig.announceDaedalusStick = v));
        l.add(new Entry("Drops", "Minos Relic", "Announce Minos Relics", () -> DianaConfig.announceMinosRelic, v -> DianaConfig.announceMinosRelic = v));
        l.add(new Entry("Drops", "Manti-core", "Announce Manti-core drops", () -> DianaConfig.announceManticore, v -> DianaConfig.announceManticore = v));
        l.add(new Entry("Drops", "Fated Stinger", "Announce Fated Stingers", () -> DianaConfig.announceFatedStinger, v -> DianaConfig.announceFatedStinger = v));
        l.add(new Entry("Drops", "Shimmering Wool", "Announce Shimmering Wool", () -> DianaConfig.announceShimmeringWool, v -> DianaConfig.announceShimmeringWool = v));
        l.add(new Entry("Drops", "Brain Food", "Announce Brain Food drops", () -> DianaConfig.announceBrainFood, v -> DianaConfig.announceBrainFood = v));
        l.add(new Entry("Drops", "Mythological Dye", "Announce Mythological Dye", () -> DianaConfig.announceMythologicalDye, v -> DianaConfig.announceMythologicalDye = v));
        l.add(new Entry("Drops", "Dwarf Turtle Shelmet", "Announce Shelmet drops", () -> DianaConfig.announceShelmet, v -> DianaConfig.announceShelmet = v));
        l.add(new Entry("Drops", "Crochet Tiger Plushie", "Announce Plushie drops", () -> DianaConfig.announcePlushie, v -> DianaConfig.announcePlushie = v));
        l.add(new Entry("Drops", "Antique Remedies", "Announce Remedies drops", () -> DianaConfig.announceRemedies, v -> DianaConfig.announceRemedies = v));
        l.add(new Entry("Drops", "Crown of Greed", "Announce Crown of Greed", () -> DianaConfig.announceCrownOfGreed, v -> DianaConfig.announceCrownOfGreed = v));
        l.add(new Entry("Drops", "Washed-up Souvenir", "Announce Souvenir drops", () -> DianaConfig.announceSouvenir, v -> DianaConfig.announceSouvenir = v));
        l.add(new Entry("Drops", "Cretan Urn", "Announce Cretan Urn drops", () -> DianaConfig.announceCretanUrn, v -> DianaConfig.announceCretanUrn = v));
        l.add(new Entry("Drops", "Hilt of Revelations", "Announce Hilt drops", () -> DianaConfig.announceHilt, v -> DianaConfig.announceHilt = v));
        l.add(new Entry("Drops", "Myth the Fish", "Announce Myth the Fish", () -> DianaConfig.announceMythTheFish, v -> DianaConfig.announceMythTheFish = v));
        l.add(new Entry("Party", "Management (!w, !ptme)", "Allow !w, !allinv, !ptme", () -> DianaConfig.pcManagement, v -> DianaConfig.pcManagement = v));
        l.add(new Entry("Party", "Stats (!profit, !stats)", "Allow !stats, !profit, !mf", () -> DianaConfig.pcStats, v -> DianaConfig.pcStats = v));
        l.add(new Entry("Party", "Mob Counts (!inq, !king)", "Allow !inq, !king, !manti", () -> DianaConfig.pcMobs, v -> DianaConfig.pcMobs = v));
        l.add(new Entry("Party", "Drop Counts (!chim, !book)", "Allow !chim, !looting, !stick", () -> DianaConfig.pcDrops, v -> DianaConfig.pcDrops = v));
        l.add(new Entry("Party", "Since Streaks (!since)", "Allow !since queries", () -> DianaConfig.pcSince, v -> DianaConfig.pcSince = v));
        l.add(new Entry("Party", "Utility (!tps, !time)", "Allow !tps, !time, !help", () -> DianaConfig.pcUtility, v -> DianaConfig.pcUtility = v));
        l.add(new Entry("Safari", "Hideonfloor Highlight", "Highlight floor critters", () -> DianaConfig.hideonfloorHighlight, v -> DianaConfig.hideonfloorHighlight = v));
        l.add(new Entry("Safari", "Duplico Finder", "Detect Duplico critters", () -> DianaConfig.duplicoFinder, v -> DianaConfig.duplicoFinder = v));
        l.add(new Entry("Safari", "Sparkling Critter Alert", "Alert on sparkling critters", () -> DianaConfig.sparklingCritterAlert, v -> DianaConfig.sparklingCritterAlert = v));
        l.add(new Entry("Safari", "Safari Drop Highlight", "Highlight string/silk drops", () -> DianaConfig.safariDropHighlight, v -> DianaConfig.safariDropHighlight = v));
        l.add(new Entry("Safari", "Hideyho Finder", "Highlight Hideyho critters", () -> DianaConfig.hideyhoFinder, v -> DianaConfig.hideyhoFinder = v));
        l.add(new Entry("Safari", "Hideonwall Highlight", "Highlight wall critters", () -> DianaConfig.hideonwallHighlight, v -> DianaConfig.hideonwallHighlight = v));
        l.add(new Entry("Safari", "Bloodbat Highlight", "Highlight Bloodbat critters", () -> DianaConfig.bloodbatHighlight, v -> DianaConfig.bloodbatHighlight = v));
        return l;
    }

    @Override
    protected void init() {
        clearWidgets();
        int pw = Math.min(460, this.width - 24), ph = Math.min(256, this.height - 20);
        int px = (this.width - pw) / 2, py = (this.height - ph) / 2;
        if (movingHud) {
            addRenderableWidget(new FlatBtn(this.width / 2 - 55, this.height - 28, 110, 18, "Done Moving HUD", 0xFF22C55E, () -> { movingHud = false; init(); }));
            return;
        }
        searchBox = new EditBox(this.font, px + pw - 196, py + 7, 122, 14, Component.literal("Search"));
        searchBox.setValue(lastQuery);
        searchBox.setHint(Component.literal("§7Search..."));
        searchBox.setResponder(q -> { lastQuery = q; page = 0; rebuildList(px, py, pw, ph); });
        addRenderableWidget(searchBox);
        addRenderableWidget(new FlatBtn(px + pw - 68, py + 7, 60, 14, "Move HUD", 0xFFFF80DF, () -> { movingHud = true; init(); }));
        int sy = py + 34;
        for (String cat : CATS) {
            String c = cat;
            addRenderableWidget(new SideTab(px + 6, sy, 76, 18, c, () -> activeCat.equals(c) && lastQuery.isEmpty(), () -> {
                activeCat = c; page = 0; lastQuery = ""; if (searchBox != null) searchBox.setValue(""); rebuildList(px, py, pw, ph);
            }));
            sy += 21;
        }
        addRenderableWidget(new FlatBtn(px + 6, py + ph - 24, 76, 16, "Close", 0xFF94A3B8, this::onClose));
        rebuildList(px, py, pw, ph);
    }

    private void rebuildList(int px, int py, int pw, int ph) {
        children().removeIf(w -> w instanceof ToggleRow || (w instanceof FlatBtn fb && (fb.label.startsWith("<") || fb.label.startsWith("Next"))));
        renderables.removeIf(w -> w instanceof ToggleRow || (w instanceof FlatBtn fb && (fb.label.startsWith("<") || fb.label.startsWith("Next"))));
        String q = lastQuery.trim().toLowerCase();
        List<Entry> filtered = new ArrayList<>();
        for (Entry e : allEntries()) {
            if (!q.isEmpty()) {
                if (e.name.toLowerCase().contains(q) || e.desc.toLowerCase().contains(q) || e.cat.toLowerCase().contains(q)) filtered.add(e);
            } else if (e.cat.equals(activeCat)) filtered.add(e);
        }
        int perPage = Math.max(4, (ph - 56) / 24);
        int maxPage = Math.max(0, (filtered.size() - 1) / perPage);
        if (page > maxPage) page = maxPage;
        int start = page * perPage, end = Math.min(filtered.size(), start + perPage);
        int rx = px + 90, rw = pw - 98, ry = py + 32;
        for (int i = start; i < end; i++) { addRenderableWidget(new ToggleRow(rx, ry, rw, 21, filtered.get(i))); ry += 23; }
        if (maxPage > 0) {
            addRenderableWidget(new FlatBtn(rx, py + ph - 22, 54, 15, "< Prev", 0xFF38BDF8, () -> { if (page > 0) { page--; rebuildList(px, py, pw, ph); } }));
            addRenderableWidget(new FlatBtn(rx + rw - 54, py + ph - 22, 54, 15, "Next >", 0xFF38BDF8, () -> { if (page < maxPage) { page++; rebuildList(px, py, pw, ph); } }));
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        if (movingHud) {
            int hx = DianaConfig.hudX, hy = DianaConfig.hudY;
            boolean down = this.minecraft != null && GLFW.glfwGetMouseButton(this.minecraft.getWindow().handle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
            if (down) {
                if (!dragging && mouseX >= hx - 4 && mouseX <= hx + 165 && mouseY >= hy - 4 && mouseY <= hy + 64) { dragging = true; dragOffX = mouseX - hx; dragOffY = mouseY - hy; }
                if (dragging) { DianaConfig.hudX = Math.max(2, Math.min(this.width - 165, mouseX - dragOffX)); DianaConfig.hudY = Math.max(2, Math.min(this.height - 64, mouseY - dragOffY)); }
            } else if (dragging) { dragging = false; DianaConfig.save(); }
            hx = DianaConfig.hudX; hy = DianaConfig.hudY;
            g.fill(hx - 4, hy - 4, hx + 165, hy + 64, 0xCC10121A);
            g.renderOutline(hx - 4, hy - 4, 169, 68, 0xFFFF80DF);
            g.text(this.font, "§6§lLootshare: §eMinos Inquisitor", hx, hy, 0xFFFFFFFF, true);
            g.text(this.font, "§7Spawner: §fStrok3z", hx, hy + 11, 0xFFFFFFFF, true);
            g.text(this.font, "§aReady (3): §fParty", hx, hy + 22, 0xFFFFFFFF, true);
            g.text(this.font, "§6§lProfit: §e88.5M §7(§a21.1M/hr§7)", hx, hy + 48, 0xFFFFFFFF, true);
            g.centeredText(this.font, "§d§lDrag HUD Box with Mouse §7(" + hx + ", " + hy + ")", this.width / 2, 12, 0xFFFFFFFF);
            super.extractRenderState(g, mouseX, mouseY, delta);
            return;
        }
        int pw = Math.min(460, this.width - 24), ph = Math.min(256, this.height - 20);
        int px = (this.width - pw) / 2, py = (this.height - ph) / 2;
        g.fill(px, py, px + pw, py + ph, 0xE810131C);
        g.fill(px, py, px + pw, py + 26, 0xFF171B26);
        g.fill(px, py + 26, px + 86, py + ph, 0xFF141822);
        g.renderOutline(px, py, pw, ph, 0xFFFF80DF);
        g.fill(px, py + 26, px + pw, py + 27, 0x44FF80DF);
        g.fill(px + 86, py + 26, px + 87, py + ph, 0x33FFFFFF);
        g.text(this.font, "§d§l✦ DIANALITE §726.2", px + 10, py + 9, 0xFFFFFFFF, true);
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    private class SideTab extends AbstractWidget {
        private final String title; private final BooleanSupplier active; private final Runnable action;
        SideTab(int x, int y, int w, int h, String title, BooleanSupplier active, Runnable action) {
            super(x, y, w, h, Component.literal(title)); this.title = title; this.active = active; this.action = action;
        }
        @Override public void onClick(net.minecraft.client.input.MouseButtonEvent e, boolean d) { action.run(); }
        @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float d) {
            boolean sel = active.getAsBoolean();
            g.fill(getX(), getY(), getX() + width, getY() + height, sel ? 0x33FF80DF : (isHovered ? 0x1AFFFFFF : 0x00000000));
            if (sel) g.fill(getX(), getY() + 2, getX() + 2, getY() + height - 2, 0xFFFF80DF);
            g.text(font, (sel ? "§d§l" : "§7") + title, getX() + 8, getY() + 5, 0xFFFFFFFF, true);
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput o) {}
    }

    private class FlatBtn extends AbstractWidget {
        final String label; private final int accent; private final Runnable action;
        FlatBtn(int x, int y, int w, int h, String label, int accent, Runnable action) {
            super(x, y, w, h, Component.literal(label)); this.label = label; this.accent = accent; this.action = action;
        }
        @Override public void onClick(net.minecraft.client.input.MouseButtonEvent e, boolean d) { action.run(); }
        @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float d) {
            g.fill(getX(), getY(), getX() + width, getY() + height, isHovered ? 0xFF262C3D : 0xFF1C2130);
            g.renderOutline(getX(), getY(), width, height, isHovered ? accent : 0x55FFFFFF);
            g.centeredText(font, label, getX() + width / 2, getY() + (height - 8) / 2, accent);
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput o) {}
    }

    private class ToggleRow extends AbstractWidget {
        private final Entry entry;
        ToggleRow(int x, int y, int w, int h, Entry entry) { super(x, y, w, h, Component.literal(entry.name)); this.entry = entry; }
        @Override public void onClick(net.minecraft.client.input.MouseButtonEvent e, boolean d) { entry.set.accept(!entry.get.getAsBoolean()); DianaConfig.save(); }
        @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float d) {
            boolean on = entry.get.getAsBoolean();
            g.fill(getX(), getY(), getX() + width, getY() + height, isHovered ? 0xFF1F2536 : 0xFF171C29);
            g.renderOutline(getX(), getY(), width, height, isHovered ? 0x66FF80DF : 0x22FFFFFF);
            g.text(font, "§f" + entry.name, getX() + 6, getY() + 3, 0xFFFFFFFF, true);
            g.text(font, "§7" + entry.desc, getX() + 6, getY() + 12, 0xFF94A3B8, false);
            int px = getX() + width - 32, py = getY() + 5;
            g.fill(px, py, px + 26, py + 11, on ? 0xFF22C55E : 0xFF334155);
            int kx = on ? px + 15 : px + 2;
            g.fill(kx, py + 2, kx + 9, py + 9, 0xFFFFFFFF);
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput o) {}
    }
}
