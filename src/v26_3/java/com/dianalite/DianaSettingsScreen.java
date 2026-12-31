package com.dianalite;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class DianaSettingsScreen extends Screen {
    private record Entry(String group, String name, String desc, BooleanSupplier get, Consumer<Boolean> set, String subTarget, int modeType) {}
    private static final String[] TABS = {"Diana", "Safari", "Slayer", "Misc"};
    private static String activeView = "Diana";
    private static int page = 0;
    public static String pendingSearch = null;
    private static boolean autoFocusSearch = false, movingHud = false;
    private static int dragTarget = 0, lastHudTarget = 1, dragOffX = 0, dragOffY = 0, lastMx = 0, lastMy = 0;
    private EditBox searchBox;
    private String lastQuery = "";
    private final List<Entry> visibleEntries = new ArrayList<>();

    public DianaSettingsScreen() { super(Component.literal("DianaLite")); }
    public static boolean isMovingHud() { return movingHud; }
    @Override public void removed() { movingHud = false; super.removed(); }

    public static DianaSettingsScreen openWithSearch(String query) {
        DianaSettingsScreen scr = new DianaSettingsScreen();
        scr.lastQuery = query != null ? query : "";
        page = 0;
        autoFocusSearch = true;
        return scr;
    }

    private List<Entry> allEntries() {
        List<Entry> l = new ArrayList<>();
        l.add(new Entry("Diana", "Chat Waypoints", "Waypoints from party/guild coords", () -> DianaConfig.chatWaypoints, v -> DianaConfig.chatWaypoints = v, "Warps", 0));
        l.add(new Entry("Diana", "Rare Mob Waypoints", "Highlight & ping shared rare mobs", () -> DianaConfig.rareMobWaypoints, v -> DianaConfig.rareMobWaypoints = v, null, 0));
        l.add(new Entry("Diana", "Elusive Mob Hitbox", "Bright blue bold F3+B hitbox on elusive mobs", () -> DianaConfig.elusiveMobHitbox, v -> DianaConfig.elusiveMobHitbox = v, null, 0));
        l.add(new Entry("Diana", "Elusive Mob Alert", "Title & chat alert when an elusive mob spawns nearby", () -> DianaConfig.elusiveMobAlert, v -> DianaConfig.elusiveMobAlert = v, null, 0));
        l.add(new Entry("Diana", "Hide Players Near Mobs", "Hide players within 6m of rare mobs", () -> DianaConfig.hidePlayersNearRareMobs, v -> DianaConfig.hidePlayersNearRareMobs = v, null, 0));
        l.add(new Entry("Diana", "Lootshare Message", "Auto-send LS Secured on mob hit", () -> DianaConfig.lootshareMessage, v -> DianaConfig.lootshareMessage = v, null, 0));
        l.add(new Entry("Diana", "Kill Time Message", "OFF / Self / Party kill timer", () -> DianaConfig.killTimeMode > 0, v -> DianaConfig.killTimeMode = (DianaConfig.killTimeMode + 1) % 3, null, 1));
        l.add(new Entry("Diana", "Cocoon Alert", "OFF / Self / Party alert when mob cocoons", () -> DianaConfig.cocoonAlertMode > 0, v -> DianaConfig.cocoonAlertMode = (DianaConfig.cocoonAlertMode + 1) % 3, null, 2));
        l.add(new Entry("Diana", "Lootshare Overlay", "Independent SBO lootshare checklist", () -> DianaConfig.lootshareOverlay, v -> DianaConfig.lootshareOverlay = v, null, 0));
        l.add(new Entry("Diana", "Profit & Coins/Hr HUD", "Live session profit & coins/hr", () -> DianaConfig.profitOverlay, v -> DianaConfig.profitOverlay = v, null, 0));
        l.add(new Entry("Diana", "Sphinx Solver", "Highlight & answer Sphinx riddles", () -> DianaConfig.sphinxSolver, v -> DianaConfig.sphinxSolver = v, null, 0));
        l.add(new Entry("Diana", "Drop Announcer", "Announce selected drops in /pc", () -> DianaConfig.dropAnnouncer, v -> DianaConfig.dropAnnouncer = v, "Drops", 0));
        l.add(new Entry("Diana", "Party Commands", "Enable !stats, !profit, !since, !w", () -> DianaConfig.partyCommands, v -> DianaConfig.partyCommands = v, "Party", 0));

        l.add(new Entry("Safari", "Hideonfloor Highlight", "Highlight floor critters", () -> DianaConfig.hideonfloorHighlight, v -> DianaConfig.hideonfloorHighlight = v, null, 0));
        l.add(new Entry("Safari", "Duplico Finder", "Detect Duplico critters", () -> DianaConfig.duplicoFinder, v -> DianaConfig.duplicoFinder = v, null, 0));
        l.add(new Entry("Safari", "Sparkling Critter Alert", "Alert on sparkling critters", () -> DianaConfig.sparklingCritterAlert, v -> DianaConfig.sparklingCritterAlert = v, null, 0));
        l.add(new Entry("Safari", "Safari Drop Highlight", "Highlight string/silk drops", () -> DianaConfig.safariDropHighlight, v -> DianaConfig.safariDropHighlight = v, null, 0));
        l.add(new Entry("Safari", "Hideyho Finder", "Highlight Hideyho critters", () -> DianaConfig.hideyhoFinder, v -> DianaConfig.hideyhoFinder = v, null, 0));
        l.add(new Entry("Safari", "Hideonwall Highlight", "Highlight wall critters", () -> DianaConfig.hideonwallHighlight, v -> DianaConfig.hideonwallHighlight = v, null, 0));
        l.add(new Entry("Slayer", "Voidgloom Hitphase HUD", "Live hits left & damage until next Voidgloom hitphase", () -> DianaConfig.voidgloomOverlay, v -> DianaConfig.voidgloomOverlay = v, null, 0));
        l.add(new Entry("Misc", "Move Boss Bar", "Relocate vanilla Boss Bar in Move HUD", () -> DianaConfig.moveBossBar, v -> DianaConfig.moveBossBar = v, "RESET_BOSSBAR", 0));
        l.add(new Entry("Safari", "Bloodbat Highlight", "Highlight Bloodbat critters", () -> DianaConfig.bloodbatHighlight, v -> DianaConfig.bloodbatHighlight = v, null, 0));

        l.add(new Entry("Warps", "/warp hub", "Hub spawn warp", () -> DianaConfig.warpHub, v -> DianaConfig.warpHub = v, null, 0));
        l.add(new Entry("Warps", "/warp castle", "Castle warp", () -> DianaConfig.warpCastle, v -> DianaConfig.warpCastle = v, null, 0));
        l.add(new Entry("Warps", "/warp museum", "Museum warp", () -> DianaConfig.warpMuseum, v -> DianaConfig.warpMuseum = v, null, 0));
        l.add(new Entry("Warps", "/warp wizard", "Wizard Tower warp", () -> DianaConfig.warpWizard, v -> DianaConfig.warpWizard = v, null, 0));
        l.add(new Entry("Warps", "/warp crypt", "Crypts warp", () -> DianaConfig.warpCrypt, v -> DianaConfig.warpCrypt = v, null, 0));
        l.add(new Entry("Warps", "/warp da", "Dark Auction warp", () -> DianaConfig.warpDa, v -> DianaConfig.warpDa = v, null, 0));
        l.add(new Entry("Warps", "/warp stonks", "Stonks / Auction warp", () -> DianaConfig.warpStonks, v -> DianaConfig.warpStonks = v, null, 0));
        l.add(new Entry("Warps", "/warp carnival", "Carnival warp", () -> DianaConfig.warpCarnival, v -> DianaConfig.warpCarnival = v, null, 0));
        l.add(new Entry("Warps", "/warp taylor", "Taylor warp", () -> DianaConfig.warpTaylor, v -> DianaConfig.warpTaylor = v, null, 0));
        l.add(new Entry("Warps", "/warp bazaar", "Bazaar warp", () -> DianaConfig.warpBazaar, v -> DianaConfig.warpBazaar = v, null, 0));
        l.add(new Entry("Drops", "Chimera", "Chimera books", () -> DianaConfig.announceChimera, v -> DianaConfig.announceChimera = v, null, 0));
        l.add(new Entry("Drops", "Looting VII", "Looting VII books", () -> DianaConfig.announceLooting7, v -> DianaConfig.announceLooting7 = v, null, 0));
        l.add(new Entry("Drops", "Daedalus Stick", "Daedalus Sticks", () -> DianaConfig.announceDaedalusStick, v -> DianaConfig.announceDaedalusStick = v, null, 0));
        l.add(new Entry("Drops", "Minos Relic", "Minos Relics", () -> DianaConfig.announceMinosRelic, v -> DianaConfig.announceMinosRelic = v, null, 0));
        l.add(new Entry("Drops", "Manti-core", "Manti-core drops", () -> DianaConfig.announceManticore, v -> DianaConfig.announceManticore = v, null, 0));
        l.add(new Entry("Drops", "Fated Stinger", "Fated Stingers", () -> DianaConfig.announceFatedStinger, v -> DianaConfig.announceFatedStinger = v, null, 0));
        l.add(new Entry("Drops", "Shimmering Wool", "Shimmering Wool", () -> DianaConfig.announceShimmeringWool, v -> DianaConfig.announceShimmeringWool = v, null, 0));
        l.add(new Entry("Drops", "Brain Food", "Brain Food drops", () -> DianaConfig.announceBrainFood, v -> DianaConfig.announceBrainFood = v, null, 0));
        l.add(new Entry("Drops", "Mythological Dye", "Mythological Dye", () -> DianaConfig.announceMythologicalDye, v -> DianaConfig.announceMythologicalDye = v, null, 0));
        l.add(new Entry("Drops", "Shelmet", "Dwarf Turtle Shelmet", () -> DianaConfig.announceShelmet, v -> DianaConfig.announceShelmet = v, null, 0));
        l.add(new Entry("Drops", "Tiger Plushie", "Crochet Tiger Plushie", () -> DianaConfig.announcePlushie, v -> DianaConfig.announcePlushie = v, null, 0));
        l.add(new Entry("Drops", "Antique Remedies", "Antique Remedies", () -> DianaConfig.announceRemedies, v -> DianaConfig.announceRemedies = v, null, 0));
        l.add(new Entry("Drops", "Crown of Greed", "Crown of Greed", () -> DianaConfig.announceCrownOfGreed, v -> DianaConfig.announceCrownOfGreed = v, null, 0));
        l.add(new Entry("Drops", "Souvenir", "Washed-up Souvenir", () -> DianaConfig.announceSouvenir, v -> DianaConfig.announceSouvenir = v, null, 0));
        l.add(new Entry("Drops", "Cretan Urn", "Cretan Urn", () -> DianaConfig.announceCretanUrn, v -> DianaConfig.announceCretanUrn = v, null, 0));
        l.add(new Entry("Drops", "Hilt of Rev.", "Hilt of Revelations", () -> DianaConfig.announceHilt, v -> DianaConfig.announceHilt = v, null, 0));
        l.add(new Entry("Drops", "Myth the Fish", "Myth the Fish", () -> DianaConfig.announceMythTheFish, v -> DianaConfig.announceMythTheFish = v, null, 0));

        l.add(new Entry("Party", "Management (!w, !ptme)", "Allow !w, !allinv, !ptme", () -> DianaConfig.pcManagement, v -> DianaConfig.pcManagement = v, null, 0));
        l.add(new Entry("Party", "Stats (!profit, !stats)", "Allow !stats, !profit, !mf", () -> DianaConfig.pcStats, v -> DianaConfig.pcStats = v, null, 0));
        l.add(new Entry("Party", "Mob Counts (!inq, !king)", "Allow !inq, !king, !manti", () -> DianaConfig.pcMobs, v -> DianaConfig.pcMobs = v, null, 0));
        l.add(new Entry("Party", "Drop Counts (!chim, !book)", "Allow !chim, !looting, !stick", () -> DianaConfig.pcDrops, v -> DianaConfig.pcDrops = v, null, 0));
        l.add(new Entry("Party", "Since Streaks (!since)", "Allow !since queries", () -> DianaConfig.pcSince, v -> DianaConfig.pcSince = v, null, 0));
        l.add(new Entry("Party", "Utility (!tps, !time)", "Allow !tps, !time, !help", () -> DianaConfig.pcUtility, v -> DianaConfig.pcUtility = v, null, 0));
        return l;
    }

    private Button invisibleBtn(int x, int y, int w, int h, Runnable action) {
        Button b = Button.builder(Component.empty(), btn -> action.run()).bounds(x, y, w, h).build();
        b.setAlpha(0.0f);
        return b;
    }

    private boolean isSubView() {
        return activeView.equals("Warps") || activeView.equals("Drops") || activeView.equals("Party");
    }

    private boolean isTwoCol() {
        return activeView.equals("Drops") && lastQuery.trim().isEmpty();
    }

    @Override
    protected void init() {
        clearWidgets();
        visibleEntries.clear();
        int pw = Math.min(430, this.width - 24), ph = Math.min(244, this.height - 20);
        int px = (this.width - pw) / 2, py = (this.height - ph) / 2;

        if (movingHud) {
            int hx = DianaConfig.hudX, hy = DianaConfig.hudY, lx = DianaConfig.lsHudX, ly = DianaConfig.lsHudY, vx = DianaConfig.vgHudX, vy = DianaConfig.vgHudY;
            int bx = (this.width / 2 - 91) + DianaConfig.bossBarOffsetX, by = 12 + DianaConfig.bossBarOffsetY;
            addRenderableWidget(Button.builder(Component.literal("§e-"), b -> { adjustHudScale(-0.1f); init(); }).bounds(this.width / 2 - 96, this.height - 26, 22, 18).build());
            addRenderableWidget(Button.builder(Component.literal("§e+"), b -> { adjustHudScale(0.1f); init(); }).bounds(this.width / 2 - 72, this.height - 26, 22, 18).build());
            addRenderableWidget(Button.builder(Component.literal("§aDone"), b -> { dragTarget = 0; DianaConfig.save(); movingHud = false; init(); }).bounds(this.width / 2 - 40, this.height - 26, 80, 18).build());
            addRenderableWidget(invisibleBtn(hx - 4, hy - 4, 169, 40, () -> {
                if (dragTarget == 0) { dragTarget = 1; dragOffX = lastMx - DianaConfig.hudX; dragOffY = lastMy - DianaConfig.hudY; }
                else { dragTarget = 0; DianaConfig.save(); init(); }
            }));
            addRenderableWidget(invisibleBtn(lx - 4, ly - 4, 149, 48, () -> {
                if (dragTarget == 0) { dragTarget = 2; dragOffX = lastMx - DianaConfig.lsHudX; dragOffY = lastMy - DianaConfig.lsHudY; }
                else { dragTarget = 0; DianaConfig.save(); init(); }
            }));
            addRenderableWidget(invisibleBtn(vx - 4, vy - 4, 154, 28, () -> {
                if (dragTarget == 0) { dragTarget = 3; dragOffX = lastMx - DianaConfig.vgHudX; dragOffY = lastMy - DianaConfig.vgHudY; }
                else { dragTarget = 0; DianaConfig.save(); init(); }
            }));
            addRenderableWidget(invisibleBtn(DianaConfig.alertHudX - 2, DianaConfig.alertHudY - 2, 160, 22, () -> {
                if (dragTarget == 0) { dragTarget = 5; dragOffX = lastMx - DianaConfig.alertHudX; dragOffY = lastMy - DianaConfig.alertHudY; }
                else { dragTarget = 0; DianaConfig.save(); init(); }
            }));
            if (DianaConfig.moveBossBar) {
                addRenderableWidget(invisibleBtn(bx - 2, by - 11, 186, 18, () -> {
                    int curBx = (this.width / 2 - 91) + DianaConfig.bossBarOffsetX;
                    int curBy = 12 + DianaConfig.bossBarOffsetY;
                    if (dragTarget == 0) { dragTarget = 4; dragOffX = lastMx - curBx; dragOffY = lastMy - curBy; }
                    else { dragTarget = 0; DianaConfig.save(); init(); }
                }));
            }
            addRenderableWidget(invisibleBtn(0, 0, this.width, this.height, () -> {
                if (dragTarget != 0) { dragTarget = 0; DianaConfig.save(); init(); }
            }));
            return;
        }

        searchBox = new EditBox(this.font, px + pw - 186, py + 7, 118, 14, Component.literal("Search"));
        searchBox.setBordered(false);
        searchBox.setValue(lastQuery);
        searchBox.setResponder(q -> {
            if (!q.equals(lastQuery)) { lastQuery = q; page = 0; init(); searchBox.setFocused(true); }
        });
        addRenderableWidget(searchBox);
        if (autoFocusSearch) { autoFocusSearch = false; setFocused(searchBox); searchBox.setFocused(true); }

        addRenderableWidget(invisibleBtn(px + pw - 60, py + 5, 52, 16, () -> { movingHud = true; init(); }));

        int sy = py + 34;
        for (String tab : TABS) {
            String t = tab;
            addRenderableWidget(invisibleBtn(px + 6, sy, 68, 18, () -> { activeView = t; page = 0; lastQuery = ""; init(); }));
            sy += 22;
        }
        addRenderableWidget(invisibleBtn(px + 6, py + ph - 22, 68, 16, this::onClose));

        String q = lastQuery.trim().toLowerCase();
        List<Entry> filtered = new ArrayList<>();
        for (Entry e : allEntries()) {
            if (!q.isEmpty()) {
                if (e.name.toLowerCase().contains(q) || e.desc.toLowerCase().contains(q)) filtered.add(e);
            } else if (e.group.equals(activeView)) filtered.add(e);
        }
        boolean twoCol = isTwoCol();
        int rowsPerPage = Math.max(4, (ph - 52) / 24);
        int perPage = twoCol ? rowsPerPage * 2 : rowsPerPage;
        int maxPage = Math.max(0, (filtered.size() - 1) / perPage);
        if (page > maxPage) page = maxPage;
        int start = page * perPage, end = Math.min(filtered.size(), start + perPage);

        int rx = px + 84, rw = pw - 92, ry = py + 32;
        int colW = (rw - 6) / 2;
        for (int i = start; i < end; i++) {
            Entry e = filtered.get(i);
            visibleEntries.add(e);
            int idx = i - start;
            int cx = twoCol ? rx + (idx % 2) * (colW + 6) : rx;
            int cy = twoCol ? ry + (idx / 2) * 24 : ry + idx * 24;
            int cw = twoCol ? colW : rw;
            if ("RESET_BOSSBAR".equals(e.subTarget)) {
                addRenderableWidget(invisibleBtn(cx + cw - 82, cy + 3, 44, 16, () -> { DianaConfig.bossBarOffsetX = 0; DianaConfig.bossBarOffsetY = 0; DianaConfig.save(); }));
                addRenderableWidget(invisibleBtn(cx, cy, cw - 84, 22, () -> { e.set.accept(!e.get.getAsBoolean()); DianaConfig.save(); }));
                addRenderableWidget(invisibleBtn(cx + cw - 36, cy, 36, 22, () -> { e.set.accept(!e.get.getAsBoolean()); DianaConfig.save(); }));
            } else if (e.subTarget != null && q.isEmpty()) {
                String target = e.subTarget;
                addRenderableWidget(invisibleBtn(cx + cw - 82, cy + 3, 44, 16, () -> { activeView = target; page = 0; init(); }));
                addRenderableWidget(invisibleBtn(cx, cy, cw - 84, 22, () -> { e.set.accept(!e.get.getAsBoolean()); DianaConfig.save(); }));
                addRenderableWidget(invisibleBtn(cx + cw - 36, cy, 36, 22, () -> { e.set.accept(!e.get.getAsBoolean()); DianaConfig.save(); }));
            } else {
                addRenderableWidget(invisibleBtn(cx, cy, cw, 22, () -> { e.set.accept(!e.get.getAsBoolean()); DianaConfig.save(); }));
            }
        }
        if (isSubView() && q.isEmpty()) {
            addRenderableWidget(invisibleBtn(rx, py + ph - 20, 62, 14, () -> { activeView = "Diana"; page = 0; init(); }));
        } else if (maxPage > 0) {
            addRenderableWidget(invisibleBtn(rx, py + ph - 20, 46, 14, () -> { if (page > 0) { page--; init(); } }));
        }
        if (maxPage > 0) {
            addRenderableWidget(invisibleBtn(rx + rw - 46, py + ph - 20, 46, 14, () -> { if (page < maxPage) { page++; init(); } }));
        }
    }

    private static void adjustHudScale(float delta) {
        if (lastHudTarget == 1) DianaConfig.hudScale = Math.max(0.5f, Math.min(2.5f, Math.round((DianaConfig.hudScale + delta) * 10f) / 10f));
        else if (lastHudTarget == 2) DianaConfig.lsHudScale = Math.max(0.5f, Math.min(2.5f, Math.round((DianaConfig.lsHudScale + delta) * 10f) / 10f));
        else if (lastHudTarget == 3) DianaConfig.vgHudScale = Math.max(0.5f, Math.min(2.5f, Math.round((DianaConfig.vgHudScale + delta) * 10f) / 10f));
        else if (lastHudTarget == 4) DianaConfig.bossBarScale = Math.max(0.5f, Math.min(2.5f, Math.round((DianaConfig.bossBarScale + delta) * 10f) / 10f));
        else if (lastHudTarget == 5) DianaConfig.alertHudScale = Math.max(0.5f, Math.min(2.5f, Math.round((DianaConfig.alertHudScale + delta) * 10f) / 10f));
        DianaConfig.save();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        if (movingHud) {
            lastMx = mouseX; lastMy = mouseY;
            int hx = DianaConfig.hudX, hy = DianaConfig.hudY, lx = DianaConfig.lsHudX, ly = DianaConfig.lsHudY, vx = DianaConfig.vgHudX, vy = DianaConfig.vgHudY, bx = (this.width / 2 - 91) + DianaConfig.bossBarOffsetX, by = 12 + DianaConfig.bossBarOffsetY;
            if (dragTarget != 0) lastHudTarget = dragTarget;
            if (dragTarget == 1) { DianaConfig.hudX = Math.max(2, Math.min(this.width - 165, mouseX - dragOffX)); DianaConfig.hudY = Math.max(2, Math.min(this.height - 36, mouseY - dragOffY)); }
            else if (dragTarget == 2) { DianaConfig.lsHudX = Math.max(2, Math.min(this.width - 145, mouseX - dragOffX)); DianaConfig.lsHudY = Math.max(2, Math.min(this.height - 44, mouseY - dragOffY)); }
            else if (dragTarget == 3) { DianaConfig.vgHudX = Math.max(2, Math.min(this.width - 150, mouseX - dragOffX)); DianaConfig.vgHudY = Math.max(2, Math.min(this.height - 24, mouseY - dragOffY)); }
            else if (dragTarget == 4) { int nbx = Math.max(2, Math.min(this.width - 182, mouseX - dragOffX)); int nby = Math.max(11, Math.min(this.height - 8, mouseY - dragOffY)); DianaConfig.bossBarOffsetX = nbx - (this.width / 2 - 91); DianaConfig.bossBarOffsetY = nby - 12; }
            else if (dragTarget == 5) { DianaConfig.alertHudX = Math.max(2, Math.min(this.width - 155, mouseX - dragOffX)); DianaConfig.alertHudY = Math.max(2, Math.min(this.height - 20, mouseY - dragOffY)); }
            hx = DianaConfig.hudX; hy = DianaConfig.hudY; lx = DianaConfig.lsHudX; ly = DianaConfig.lsHudY;
            g.pose().pushMatrix(); g.pose().translate((float) hx, (float) hy); g.pose().scale(DianaConfig.hudScale, DianaConfig.hudScale);
            g.fill(-3, -3, 162, 28, 0xF205070B);
            g.text(this.font, "§6§lProfit: §e88.5M §7(§a21.1M/hr§7)", 0, 0, 0xFFFFFFFF, true);
            g.text(this.font, "§7Chims: §e2 §7| Looting VII: §e1", 0, 11, 0xFFFFFFFF, true);
            g.pose().popMatrix();
            g.pose().pushMatrix(); g.pose().translate((float) lx, (float) ly); g.pose().scale(DianaConfig.lsHudScale, DianaConfig.lsHudScale);
            g.fill(-3, -3, 142, 42, 0xF205070B);
            g.text(this.font, "§6§lLootshare: §eMinos Inquisitor", 0, 0, 0xFFFFFFFF, true);
            g.text(this.font, "§7Spawner: §fStrok3z", 0, 10, 0xFFFFFFFF, true);
            g.text(this.font, "§aReady (§e1§7/§e2§a):", 0, 20, 0xFFFFFFFF, true);
            g.text(this.font, " §a✔ §fStrok3z §c✘ §7Party2", 0, 30, 0xFFFFFFFF, true);
            g.pose().popMatrix();
            vx = DianaConfig.vgHudX; vy = DianaConfig.vgHudY;
            g.pose().pushMatrix(); g.pose().translate((float) vx, (float) vy); g.pose().scale(DianaConfig.vgHudScale, DianaConfig.vgHudScale);
            g.fill(-3, -3, 150, 23, 0xF205070B);
            g.text(this.font, "§5§lVoidgloom Seraph", 0, 0, 0xFFFFFFFF, true);
            g.text(this.font, "§dHits Left: §e§l42", 0, 11, 0xFFFFFFFF, true);
            g.pose().popMatrix();
            if (DianaConfig.moveBossBar) { bx = (this.width / 2 - 91) + DianaConfig.bossBarOffsetX; by = 12 + DianaConfig.bossBarOffsetY; g.pose().pushMatrix(); g.pose().translate((float) bx, (float) by); g.pose().scale(DianaConfig.bossBarScale, DianaConfig.bossBarScale); g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("boss_bar/pink_background"), 0, 0, 182, 5); g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("boss_bar/pink_progress"), 182, 5, 0, 0, 0, 0, 145, 5); g.centeredText(this.font, "§fBoss Bar", 91, -9, 0xFFFFFFFF); g.pose().popMatrix(); }
            g.centeredText(this.font, "§fClick any HUD overlay to move it, click again to place", this.width / 2, this.height - 22, 0xFFCBD5E1);
            int ax = DianaConfig.alertHudX, ay = DianaConfig.alertHudY; g.pose().pushMatrix(); g.pose().translate((float) ax, (float) ay); g.pose().scale(DianaConfig.alertHudScale, DianaConfig.alertHudScale); g.fill(0, 0, 156, 18, 0xCC0D1017); g.fill(0, 0, 2, 18, 0xFFFF80DF); g.centeredText(this.font, "§e§l⚠ §fMinos Inquisitor §aNearby!", 78, 5, 0xFFFFFFFF); g.pose().popMatrix();
            String[] tNames = {"", "Profit HUD", "Lootshare HUD", "Voidgloom HUD", "Boss Bar", "Mob Alert"};
            float[] tScales = {1.0f, DianaConfig.hudScale, DianaConfig.lsHudScale, DianaConfig.vgHudScale, DianaConfig.bossBarScale, DianaConfig.alertHudScale};
            g.centeredText(this.font, "§eSelected: §f" + tNames[lastHudTarget] + " §7(§b" + String.format("%.1fx", tScales[lastHudTarget]) + "§7)", this.width / 2, this.height - 38, 0xFFFFFFFF);
            super.extractRenderState(g, mouseX, mouseY, delta);
            return;
        }

        int pw = Math.min(430, this.width - 24), ph = Math.min(244, this.height - 20);
        int px = (this.width - pw) / 2, py = (this.height - ph) / 2;

        g.fill(px, py, px + pw, py + ph, 0xF00D1017);
        g.fill(px, py, px + 78, py + ph, 0xFF121620);
        g.fill(px, py + 25, px + pw, py + 26, 0x22FFFFFF);
        g.text(this.font, "§d§lDianaLite", px + 11, py + 9, 0xFFFFFFFF, true);

        int mx = px + pw - 60, my = py + 5;
        boolean mHov = mouseX >= mx && mouseX <= mx + 52 && mouseY >= my && mouseY <= my + 16;
        g.fill(mx, my, mx + 52, my + 16, mHov ? 0x33FF80DF : 0x1AFF80DF);
        g.centeredText(this.font, "§dMove HUD", mx + 26, my + 4, 0xFFFF80DF);

        int sx = px + pw - 190, syBox = py + 5;
        g.fill(sx, syBox, sx + 124, syBox + 16, 0xFF181D2A);

        int sy = py + 34;
        for (String tab : TABS) {
            boolean sel = (tab.equals("Diana") && (activeView.equals("Diana") || isSubView()) || tab.equals(activeView)) && lastQuery.trim().isEmpty();
            boolean hov = mouseX >= px + 6 && mouseX <= px + 74 && mouseY >= sy && mouseY <= sy + 18;
            if (sel) { g.fill(px + 6, sy, px + 74, sy + 18, 0x26FF80DF); g.fill(px + 6, sy + 3, px + 8, sy + 15, 0xFFFF80DF); }
            else if (hov) g.fill(px + 6, sy, px + 74, sy + 18, 0x12FFFFFF);
            g.text(this.font, (sel ? "§f§l" : "§7") + tab, px + 14, sy + 5, 0xFFFFFFFF, false);
            sy += 22;
        }
        boolean cHov = mouseX >= px + 6 && mouseX <= px + 74 && mouseY >= py + ph - 22 && mouseY <= py + ph - 6;
        g.text(this.font, cHov ? "§fClose" : "§7Close", px + 14, py + ph - 18, 0xFFFFFFFF, false);

        String q = lastQuery.trim().toLowerCase();
        int total = 0;
        for (Entry e : allEntries()) if ((!q.isEmpty() && (e.name.toLowerCase().contains(q) || e.desc.toLowerCase().contains(q))) || (q.isEmpty() && e.group.equals(activeView))) total++;
        boolean twoCol = isTwoCol();
        int rowsPerPage = Math.max(4, (ph - 52) / 24);
        int perPage = twoCol ? rowsPerPage * 2 : rowsPerPage;
        int maxPage = Math.max(0, (total - 1) / perPage);

        int rx = px + 84, rw = pw - 92, ry = py + 32;
        int colW = (rw - 6) / 2;
        for (int i = 0; i < visibleEntries.size(); i++) {
            Entry e = visibleEntries.get(i);
            int cx = twoCol ? rx + (i % 2) * (colW + 6) : rx;
            int cy = twoCol ? ry + (i / 2) * 24 : ry + i * 24;
            int cw = twoCol ? colW : rw;
            boolean hov = mouseX >= cx && mouseX <= cx + cw && mouseY >= cy && mouseY <= cy + 22;
            boolean on = e.get.getAsBoolean();
            g.fill(cx, cy, cx + cw, cy + 22, hov ? 0xFF1A2030 : 0xFF131824);
            if (twoCol) {
                g.text(this.font, "§f" + e.name, cx + 6, cy + 7, 0xFFFFFFFF, false);
            } else {
                g.text(this.font, "§f" + e.name, cx + 7, cy + 3, 0xFFFFFFFF, false);
                g.text(this.font, "§7" + e.desc, cx + 7, cy + 12, 0xFF64748B, false);
            }
            if ("RESET_BOSSBAR".equals(e.subTarget)) {
                int rbx = cx + cw - 82, rby = cy + 4;
                boolean rbHov = mouseX >= rbx && mouseX <= rbx + 44 && mouseY >= rby && mouseY <= rby + 14;
                g.fill(rbx, rby, rbx + 44, rby + 14, rbHov ? 0x33FF6B6B : 0x1AFF6B6B);
                g.centeredText(this.font, "§cReset", rbx + 22, rby + 3, 0xFFFF8080);
            } else if (e.subTarget != null && q.isEmpty()) {
                int bx = cx + cw - 82, by = cy + 4;
                boolean bHov = mouseX >= bx && mouseX <= bx + 44 && mouseY >= by && mouseY <= by + 14;
                g.fill(bx, by, bx + 44, by + 14, bHov ? 0xFF283147 : 0xFF1E2536);
                g.centeredText(this.font, "§e" + e.subTarget, bx + 22, by + 3, 0xFFFACC15);
            }
            if (e.modeType > 0) {
                int bx = cx + cw - 46, by = cy + 4;
                int mode = e.modeType == 1 ? DianaConfig.killTimeMode : DianaConfig.cocoonAlertMode;
                int bgCol = mode == 2 ? 0xFF2563EB : (mode == 1 ? 0xFF22C55E : 0xFF2A3244);
                String lbl = mode == 2 ? "§fParty" : (mode == 1 ? "§fSelf" : "§7OFF");
                g.fill(bx, by, bx + 38, by + 14, bgCol);
                g.centeredText(this.font, lbl, bx + 19, by + 3, 0xFFFFFFFF);
            } else {
                int tx = cx + cw - 30, ty = cy + 6;
                g.fill(tx, ty, tx + 22, ty + 10, on ? 0xFF22C55E : 0xFF2A3244);
                int kx = on ? tx + 13 : tx + 2;
                g.fill(kx, ty + 2, kx + 7, ty + 8, 0xFFFFFFFF);
            }
        }
        if (isSubView() && q.isEmpty()) {
            g.text(this.font, "§e< Back", rx + 4, py + ph - 16, 0xFFFACC15, false);
        } else if (maxPage > 0) {
            g.text(this.font, page > 0 ? "§b< Prev" : "§8< Prev", rx + 4, py + ph - 16, 0xFFFFFFFF, false);
        }
        if (maxPage > 0) {
            g.centeredText(this.font, "§7" + (page + 1) + " / " + (maxPage + 1), rx + rw / 2, py + ph - 16, 0xFF94A3B8);
            g.text(this.font, page < maxPage ? "§bNext >" : "§8Next >", rx + rw - 42, py + ph - 16, 0xFFFFFFFF, false);
        }

        super.extractRenderState(g, mouseX, mouseY, delta);
        if (searchBox != null && searchBox.getValue().isEmpty() && !searchBox.isFocused()) {
            g.text(this.font, "§8Search...", sx + 5, syBox + 4, 0xFF64748B, false);
        }
    }
}
