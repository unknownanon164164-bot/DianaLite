package com.dianalite;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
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
    public static String pendingSearch = null;
    private static boolean autoFocusSearch = false;
    private static boolean movingHud = false;
    private static int dragTarget = 0, dragOffX = 0, dragOffY = 0;

    public static DianaSettingsScreen openWithSearch(String query) {
        DianaSettingsScreen scr = new DianaSettingsScreen();
        scr.lastQuery = query != null ? query : "";
        page = 0;
        autoFocusSearch = true;
        return scr;
    }
    private EditBox searchBox;
    private String lastQuery = "";
    private final List<Entry> visibleEntries = new ArrayList<>();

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

    private static void drawBorder(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c);
        g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y, x + 1, y + h, c);
        g.fill(x + w - 1, y, x + w, y + h, c);
    }

    @Override
    protected void init() {
        clearWidgets();
        visibleEntries.clear();
        int pw = Math.min(460, this.width - 24), ph = Math.min(256, this.height - 20);
        int px = (this.width - pw) / 2, py = (this.height - ph) / 2;

        if (movingHud) {
            addRenderableWidget(Button.builder(Component.literal("§a§lDone Moving HUD"), b -> { movingHud = false; init(); }).bounds(this.width / 2 - 58, this.height - 26, 116, 18).build());
            return;
        }

        searchBox = new EditBox(this.font, px + pw - 204, py + 6, 128, 15, Component.literal("Search"));
        searchBox.setValue(lastQuery);
        searchBox.setResponder(q -> {
            if (!q.equals(lastQuery)) { lastQuery = q; page = 0; init(); searchBox.setFocused(true); }
        });
        addRenderableWidget(searchBox);
        if (autoFocusSearch) { autoFocusSearch = false; setFocused(searchBox); searchBox.setFocused(true); }
        addRenderableWidget(Button.builder(Component.literal("§dMove HUD"), b -> { movingHud = true; init(); }).bounds(px + pw - 70, py + 6, 62, 15).build());

        int sy = py + 32;
        for (String cat : CATS) {
            String c = cat;
            boolean sel = activeCat.equals(c) && lastQuery.trim().isEmpty();
            addRenderableWidget(Button.builder(Component.literal((sel ? "§d§l▸ " : "§7") + c), b -> {
                activeCat = c; page = 0; lastQuery = ""; init();
            }).bounds(px + 6, sy, 74, 18).build());
            sy += 20;
        }
        addRenderableWidget(Button.builder(Component.literal("§cClose"), b -> this.onClose()).bounds(px + 6, py + ph - 24, 74, 17).build());

        String q = lastQuery.trim().toLowerCase();
        List<Entry> filtered = new ArrayList<>();
        for (Entry e : allEntries()) {
            if (!q.isEmpty()) {
                if (e.name.toLowerCase().contains(q) || e.desc.toLowerCase().contains(q) || e.cat.toLowerCase().contains(q)) filtered.add(e);
            } else if (e.cat.equals(activeCat)) filtered.add(e);
        }
        int perPage = Math.max(4, (ph - 56) / 23);
        int maxPage = Math.max(0, (filtered.size() - 1) / perPage);
        if (page > maxPage) page = maxPage;
        int start = page * perPage, end = Math.min(filtered.size(), start + perPage);

        int rx = px + 88, rw = pw - 96, ry = py + 31;
        for (int i = start; i < end; i++) {
            Entry e = filtered.get(i);
            visibleEntries.add(e);
            addRenderableWidget(Button.builder(Component.literal(e.get.getAsBoolean() ? "§a§lON" : "§c§lOFF"), b -> {
                boolean next = !e.get.getAsBoolean();
                e.set.accept(next);
                DianaConfig.save();
                b.setMessage(Component.literal(next ? "§a§lON" : "§c§lOFF"));
            }).bounds(rx + rw - 42, ry + 2, 38, 16).build());
            ry += 23;
        }
        if (maxPage > 0) {
            addRenderableWidget(Button.builder(Component.literal("§b< Prev"), b -> { if (page > 0) { page--; init(); } }).bounds(rx, py + ph - 23, 52, 16).build());
            addRenderableWidget(Button.builder(Component.literal("§bNext >"), b -> { if (page < maxPage) { page++; init(); } }).bounds(rx + rw - 52, py + ph - 23, 52, 16).build());
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        if (movingHud) {
            int hx = DianaConfig.hudX, hy = DianaConfig.hudY;
            int lx = DianaConfig.lsHudX, ly = DianaConfig.lsHudY;
            boolean down = this.minecraft != null && GLFW.glfwGetMouseButton(this.minecraft.getWindow().handle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
            if (down) {
                if (dragTarget == 0) {
                    if (mouseX >= lx - 4 && mouseX <= lx + 150 && mouseY >= ly - 4 && mouseY <= ly + 52) { dragTarget = 2; dragOffX = mouseX - lx; dragOffY = mouseY - ly; }
                    else if (mouseX >= hx - 4 && mouseX <= hx + 165 && mouseY >= hy - 4 && mouseY <= hy + 44) { dragTarget = 1; dragOffX = mouseX - hx; dragOffY = mouseY - hy; }
                }
                if (dragTarget == 1) { DianaConfig.hudX = Math.max(2, Math.min(this.width - 165, mouseX - dragOffX)); DianaConfig.hudY = Math.max(2, Math.min(this.height - 44, mouseY - dragOffY)); }
                else if (dragTarget == 2) { DianaConfig.lsHudX = Math.max(2, Math.min(this.width - 150, mouseX - dragOffX)); DianaConfig.lsHudY = Math.max(2, Math.min(this.height - 52, mouseY - dragOffY)); }
            } else if (dragTarget != 0) { dragTarget = 0; DianaConfig.save(); }
            hx = DianaConfig.hudX; hy = DianaConfig.hudY;
            lx = DianaConfig.lsHudX; ly = DianaConfig.lsHudY;
            g.fill(hx - 4, hy - 4, hx + 165, hy + 44, 0xCC10121A);
            drawBorder(g, hx - 4, hy - 4, 169, 48, 0xFFFF80DF);
            g.text(this.font, "§6§lProfit: §e88.5M §7(§a21.1M/hr§7)", hx, hy, 0xFFFFFFFF, true);
            g.text(this.font, "§7Chims: §e2 §7| Looting VII: §e1", hx, hy + 12, 0xFFFFFFFF, true);
            g.text(this.font, "§8[Profit HUD]", hx, hy + 28, 0xFF94A3B8, false);

            g.fill(lx - 4, ly - 4, lx + 150, ly + 52, 0xCC10131C);
            drawBorder(g, lx - 4, ly - 4, 154, 56, 0xFFFFAA00);
            g.text(this.font, "§6§lLootshare: §eMinos Inquisitor §7(54s)", lx, ly, 0xFFFFFFFF, true);
            g.text(this.font, "§7Spawner: §bStrok3z", lx, ly + 11, 0xFFFFFFFF, true);
            g.text(this.font, "§aReady (2) §8| §a:heavy_check_mark: LS Ready", lx, ly + 22, 0xFFFFFFFF, true);
            g.text(this.font, " §a:heavy_check_mark: §fStrok3z", lx, ly + 33, 0xFFFFFFFF, true);
            g.centeredText(this.font, "§d§lDrag Profit HUD & Lootshare Overlay Independently", this.width / 2, 12, 0xFFFFFFFF);
            super.extractRenderState(g, mouseX, mouseY, delta);
            return;
        }
        int pw = Math.min(460, this.width - 24), ph = Math.min(256, this.height - 20);
        int px = (this.width - pw) / 2, py = (this.height - ph) / 2;
        g.fill(px, py, px + pw, py + ph, 0xE810131C);
        g.fill(px, py, px + pw, py + 26, 0xFF171B26);
        g.fill(px, py + 26, px + 84, py + ph, 0xFF141822);
        drawBorder(g, px, py, pw, ph, 0xFFFF80DF);
        g.fill(px, py + 26, px + pw, py + 27, 0x55FF80DF);
        g.fill(px + 84, py + 26, px + 85, py + ph, 0x33FFFFFF);
        g.text(this.font, "§d§l✦ DIANALITE §726.2", px + 10, py + 9, 0xFFFFFFFF, true);

        int rx = px + 88, rw = pw - 96, ry = py + 31;
        for (Entry e : visibleEntries) {
            boolean hov = mouseX >= rx && mouseX <= rx + rw && mouseY >= ry && mouseY <= ry + 20;
            g.fill(rx, ry, rx + rw, ry + 20, hov ? 0xFF1F2536 : 0xFF171C29);
            drawBorder(g, rx, ry, rw, 20, hov ? 0x66FF80DF : 0x22FFFFFF);
            g.text(this.font, "§f" + e.name, rx + 6, ry + 2, 0xFFFFFFFF, true);
            g.text(this.font, "§7" + e.desc, rx + 6, ry + 11, 0xFF94A3B8, false);
            ry += 23;
        }
        super.extractRenderState(g, mouseX, mouseY, delta);
        if (searchBox != null && searchBox.getValue().isEmpty() && !searchBox.isFocused()) {
            g.text(this.font, "§7Search settings...", searchBox.getX() + 5, searchBox.getY() + 4, 0xFF94A3B8, false);
        }
    }
}
