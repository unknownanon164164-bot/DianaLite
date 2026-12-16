package com.dianalite;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import java.io.*;
import java.nio.file.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PartyCommands {
    private static final Pattern PARTY_MSG = Pattern.compile("^Party > (?:\\[[^\\]]+\\] )*([A-Za-z0-9_]{1,16}):\\s*(![a-zA-Z0-9]+)(?:\\s+(.*))?$");
    private static final Pattern MF_PATTERN = Pattern.compile("\\(\\+?([0-9.,]+)%?[^)]*Magic Find\\)", Pattern.CASE_INSENSITIVE);

    private static final Map<String, Integer> COUNTS = new HashMap<>();
    private static final Map<String, Integer> SINCE = new HashMap<>();
    private static final Set<String> BLOCKED = new HashSet<>();
    private static long sessionStart = System.currentTimeMillis();
    private static long savedElapsedMs = 0L;
    private static long lastSaveTime = 0L;
    private static long lastBurrowFeatherTime = 0L;
    private static final Path STATS_PATH = Paths.get("config", "dianalite_stats.properties");
    private static double highestMf = 0.0;
    private static final java.util.Map<String, Double> DROP_MF = new java.util.LinkedHashMap<>();
    private static long lastCommandTime = 0L;

    private static double lastPlayerX = Double.NaN, lastPlayerZ = Double.NaN;
    private static float lastYaw = Float.NaN, lastPitch = Float.NaN;
    private static long lastActiveTime = System.currentTimeMillis();
    private static long lastTickMs = 0L;
    private static boolean inHubArea = true;
    private static int hubCheckTicks = 0;

    private static boolean checkInHub(Minecraft mc) {
        if (mc.level == null) return false;
        var sb = mc.level.getScoreboard();
        var sidebar = sb.getDisplayObjective(net.minecraft.world.scores.DisplaySlot.SIDEBAR);
        if (sidebar != null) {
            for (var score : sb.listPlayerScores(sidebar)) {
                String owner = score.owner().replaceAll("§.", "").toLowerCase();
                var team = sb.getPlayersTeam(score.owner());
                String line = team != null ? (team.getPlayerPrefix().getString() + owner + team.getPlayerSuffix().getString()).replaceAll("§.", "").toLowerCase() : owner;
                if (line.contains("village") || line.contains("forest") || line.contains("mountain") || line.contains("ruins") || line.contains("graveyard") || line.contains("wilderness") || line.contains("colosseum") || line.contains("wizard") || line.contains("farm") || line.contains("hub") || line.contains("castle") || line.contains("archery") || line.contains("tavern") || line.contains("coal mine")) return true;
                if (line.contains("your island") || line.contains("dungeon") || line.contains("crimson") || line.contains("end") || line.contains("dwarven") || line.contains("crystal") || line.contains("park") || line.contains("barn") || line.contains("desert") || line.contains("spider") || line.contains("safari") || line.contains("galatea") || line.contains("rift")) return false;
            }
        }
        return inHubArea;
    }

    private static long getActiveElapsedMs() {
        return Math.max(1000L, savedElapsedMs);
    }

    private static long lastTpsSampleTime = 0L;
    private static int ticksSinceSample = 0;
    private static double estimatedTps = 20.0;

    private static void inc(String key) { COUNTS.put(key, COUNTS.getOrDefault(key, 0) + 1); }
    private static void add(String key, int amt) { COUNTS.put(key, COUNTS.getOrDefault(key, 0) + amt); }
    public static int getTotalDrops(String key) {
        if (key == null) return 0;
        return switch (key) {
            case "chim" -> get("chim") + get("lschim");
            case "book" -> get("book") + get("lsbook");
            case "core" -> get("core") + get("lscore");
            case "wool" -> get("wool") + get("lsshimmering");
            case "stinger" -> get("stinger") + get("lsstinger");
            case "brain" -> get("brain") + get("lsbrain");
            default -> get(key);
        };
    }

    private static int get(String key) { return COUNTS.getOrDefault(key, 0); }

    private static void incSince(String key) { SINCE.put(key, SINCE.getOrDefault(key, 0) + 1); }
    private static void resetSince(String key) { SINCE.put(key, 0); }
    private static int getSince(String key) { return SINCE.getOrDefault(key, 0); }


    public static void loadStats() {
        try {
            if (!Files.exists(STATS_PATH)) return;
            Properties p = new Properties();
            try (InputStream in = Files.newInputStream(STATS_PATH)) { p.load(in); }
            COUNTS.clear();
            SINCE.clear();
            DROP_MF.clear();
            for (String k : p.stringPropertyNames()) {
                if (k.startsWith("c.")) COUNTS.put(k.substring(2), Integer.parseInt(p.getProperty(k, "0")));
                else if (k.startsWith("s.")) SINCE.put(k.substring(2), Integer.parseInt(p.getProperty(k, "0")));
                else if (k.startsWith("mf.")) DROP_MF.put(k.substring(3), Double.parseDouble(p.getProperty(k, "0.0")));
            }
            savedElapsedMs = Long.parseLong(p.getProperty("elapsedMs", "0"));
            highestMf = Double.parseDouble(p.getProperty("highestMf", "0.0"));
            sessionStart = System.currentTimeMillis();
        } catch (Exception ignored) {}
    }

    public static void saveStats() {
        try {
            Files.createDirectories(STATS_PATH.getParent());
            Properties p = new Properties();
            for (var e : COUNTS.entrySet()) p.setProperty("c." + e.getKey(), String.valueOf(e.getValue()));
            for (var e : SINCE.entrySet()) p.setProperty("s." + e.getKey(), String.valueOf(e.getValue()));
            for (var e : DROP_MF.entrySet()) p.setProperty("mf." + e.getKey(), String.valueOf(e.getValue()));
            long totalMs = getActiveElapsedMs();
            p.setProperty("elapsedMs", String.valueOf(Math.max(0L, totalMs)));
            p.setProperty("highestMf", String.valueOf(highestMf));
            try (OutputStream out = Files.newOutputStream(STATS_PATH)) { p.store(out, "DianaLite Persistent Session Stats"); }
            lastSaveTime = System.currentTimeMillis();
        } catch (Exception ignored) {}
    }

    public static void printLocalProfit() {
        long totalMs = getActiveElapsedMs();
        double hrs = Math.max(1.0 / 60.0, totalMs / 3_600_000.0);
        double totalCoins = get("coins") + calcDropCoins();
        double coinsPerHr = totalCoins / hrs;
        DianaLiteMod.chatMsg("§6§l[DianaLite] Profit: §e" + PriceTracker.formatCoins(totalCoins) + " §7(§a" + PriceTracker.formatCoins(coinsPerHr) + "/hr§7)");
        java.util.List<java.util.Map.Entry<String, Double>> entries = new java.util.ArrayList<>();
        double dug = get("coins");
        if (dug > 0) entries.add(java.util.Map.entry("§7  - Dug Coins: §e" + PriceTracker.formatCoins(dug), dug));
        Object[][] items = {
            {"Chims", get("chim") + get("lschim"), PriceTracker.get("chim")},
            {"Looting VII", get("book") + get("lsbook"), PriceTracker.get("book")},
            {"Dyes", get("dye"), PriceTracker.get("dye")},
            {"Braided", get("braided"), PriceTracker.get("braided")},
            {"Cores", get("core") + get("lscore"), PriceTracker.get("core")},
            {"Wool", get("wool") + get("lsshimmering"), PriceTracker.get("wool")},
            {"Relics", get("relic"), PriceTracker.get("relic")},
            {"Stingers", get("stinger") + get("lsstinger"), PriceTracker.get("stinger")},
            {"Brain Food", get("brain") + get("lsbrain"), PriceTracker.get("brain")},
            {"Sticks", get("stick"), PriceTracker.get("stick")},
            {"Crowns", get("crown"), PriceTracker.get("crown")},
            {"Myth", get("myth"), PriceTracker.get("myth")},
            {"Feathers", get("feather"), PriceTracker.get("feather")},
            {"Shelmets", get("shelmet"), PriceTracker.get("shelmet")},
            {"Souvenirs", get("souvenir"), PriceTracker.get("souvenir")},
            {"Urns", get("urn"), PriceTracker.get("urn")},
            {"Plushies", get("plushie"), PriceTracker.get("plushie")},
            {"Remedies", get("remedy"), PriceTracker.get("remedy")},
            {"Hilts", get("hilt"), PriceTracker.get("hilt")},
            {"Frags", get("fragment"), PriceTracker.get("fragment")},
            {"E-Gold Blocks", get("egoldblock"), PriceTracker.get("egoldblock")},
            {"E-Gold", get("egold"), PriceTracker.get("egold")},
            {"E-Claws", get("eclaw"), PriceTracker.get("eclaw")},
            {"Claws", get("claw"), PriceTracker.get("claw")}
        };
        for (Object[] it : items) {
            int cnt = (int) it[1];
            double val = cnt * (double) it[2];
            if (cnt > 0 && val > 0) entries.add(java.util.Map.entry("§7  - " + it[0] + ": §e" + PriceTracker.formatCoins(val) + " §8(" + cnt + ")", val));
        }
        entries.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        if (entries.isEmpty()) DianaLiteMod.chatMsg("§7  No drops recorded yet.");
        else for (var e : entries) DianaLiteMod.chatMsg(e.getKey());
    }

    public static void printLocalStats() {
        long totalMs = getActiveElapsedMs();
        long mins = totalMs / 60000L;
        double hrs = Math.max(1.0 / 60.0, totalMs / 3_600_000.0);
        int bHr = (int) (get("burrows") / hrs);
        DianaLiteMod.chatMsg("§6§l[DianaLite] Session Stats §7(" + (mins / 60) + "h " + (mins % 60) + "m active):");
        DianaLiteMod.chatMsg("§7  Burrows: §f" + get("burrows") + " §7(" + bHr + "/hr) | Mobs: §f" + get("mobs"));
        DianaLiteMod.chatMsg("§7  Inqs: §e" + get("inq") + " §8(LS: " + get("lsinq") + ") §7| Sphinx: §e" + get("sphinx") + " §8(LS: " + get("sphinxls") + ") §7| Manti: §e" + get("manti") + " §8(LS: " + get("mantils") + ") §7| King: §e" + get("king") + " §8(LS: " + get("kingls") + ")");
        DianaLiteMod.chatMsg("§7  Chims: §6" + (get("chim") + get("lschim")) + " §7| Looting VII: §6" + (get("book") + get("lsbook")) + " §7| Cores: §6" + (get("core") + get("lscore")) + " §7| Wool: §6" + (get("wool") + get("lsshimmering")) + " §7| Sticks: §6" + get("stick") + " §7| Relics: §6" + get("relic"));
    }

    public static void resetSession() {
        COUNTS.clear();
        SINCE.clear();
        DROP_MF.clear();
        sessionStart = System.currentTimeMillis();
        savedElapsedMs = 0L;
        highestMf = 0.0;
        saveStats();
        PriceTracker.refreshIfNeeded();
    }

    private static String dropStats(String label, String key, String lsKey, int kills, String mobPlural, String sinceKey) {
        int c = get(key), ls = lsKey != null ? get(lsKey) : 0;
        int total = c + ls;
        String base = label + ": " + c + (lsKey != null ? " (LS: " + ls + ")" : "");
        if (kills > 0 && total > 0) {
            double pct = (total * 100.0) / kills;
            double oneIn = (double) kills / total;
            base += String.format(" | %.1f%% (1 in %.1f %s)", pct, oneIn, mobPlural);
        } else if (kills > 0) {
            base += " | 0.0% (0/" + kills + " " + mobPlural + ")";
        }
        if (sinceKey != null) base += " | Since: " + getSince(sinceKey) + " " + mobPlural;
        return base;
    }

    private static String mobStats(String label, String key, String lsKey, String sinceKey) {
        int c = get(key), ls = get(lsKey), mobs = get("mobs");
        String base = label + ": " + c + " (LS: " + ls + ")";
        if (mobs > 0) base += String.format(" | %.1f%% of Mobs", (c * 100.0) / mobs);
        return base + " | Since: " + getSince(sinceKey) + " Burrows";
    }

    private static String buildProfitSummary(double totalCoins, double coinsPerHr) {
        StringBuilder sb = new StringBuilder("Profit: " + PriceTracker.formatCoins(totalCoins) + " (" + PriceTracker.formatCoins(coinsPerHr) + "/hr)");
        Object[][] items = {
            {"Chims", get("chim") + get("lschim")},
            {"Looting VII", get("book") + get("lsbook")},
            {"Dyes", get("dye")},
            {"Braided", get("braided")},
            {"Cores", get("core") + get("lscore")},
            {"Wool", get("wool") + get("lsshimmering")},
            {"Relics", get("relic")},
            {"Stingers", get("stinger") + get("lsstinger")},
            {"Brain Food", get("brain") + get("lsbrain")},
            {"Sticks", get("stick")},
            {"Crowns", get("crown")},
            {"Myth", get("myth")},
            {"Feathers", get("feather")},
            {"Shelmets", get("shelmet")},
            {"Souvenirs", get("souvenir")},
            {"Urns", get("urn")},
            {"Plushies", get("plushie")},
            {"Remedies", get("remedy")},
            {"Hilts", get("hilt")},
            {"Frags", get("fragment")},
            {"Claws", get("claw")}
        };
        for (Object[] it : items) {
            int count = (int) it[1];
            if (count > 0) {
                String part = " | " + it[0] + ": " + count;
                if (sb.length() + part.length() <= 240) sb.append(part);
            }
        }
        return sb.toString();
    }

    private static void sendProfitSummary(double totalCoins, double coinsPerHr) {
        java.util.List<java.util.Map.Entry<String, Double>> entries = new java.util.ArrayList<>();
        double dug = get("coins");
        if (dug > 0) entries.add(java.util.Map.entry("Dug: " + PriceTracker.formatCoins(dug), dug));
        Object[][] items = {
            {"Chims", get("chim") + get("lschim"), PriceTracker.get("chim")},
            {"Looting VII", get("book") + get("lsbook"), PriceTracker.get("book")},
            {"Dyes", get("dye"), PriceTracker.get("dye")},
            {"Braided", get("braided"), PriceTracker.get("braided")},
            {"Cores", get("core") + get("lscore"), PriceTracker.get("core")},
            {"Wool", get("wool") + get("lsshimmering"), PriceTracker.get("wool")},
            {"Relics", get("relic"), PriceTracker.get("relic")},
            {"Stingers", get("stinger") + get("lsstinger"), PriceTracker.get("stinger")},
            {"Brain Food", get("brain") + get("lsbrain"), PriceTracker.get("brain")},
            {"Sticks", get("stick"), PriceTracker.get("stick")},
            {"Crowns", get("crown"), PriceTracker.get("crown")},
            {"Myth", get("myth"), PriceTracker.get("myth")},
            {"Feathers", get("feather"), PriceTracker.get("feather")},
            {"Shelmets", get("shelmet"), PriceTracker.get("shelmet")},
            {"Souvenirs", get("souvenir"), PriceTracker.get("souvenir")},
            {"Urns", get("urn"), PriceTracker.get("urn")},
            {"Plushies", get("plushie"), PriceTracker.get("plushie")},
            {"Remedies", get("remedy"), PriceTracker.get("remedy")},
            {"Hilts", get("hilt"), PriceTracker.get("hilt")},
            {"Frags", get("fragment"), PriceTracker.get("fragment")},
            {"Claws", get("claw"), PriceTracker.get("claw")}
        };
        for (Object[] it : items) {
            int cnt = (int) it[1];
            double unit = (double) it[2];
            double val = cnt * unit;
            if (cnt > 0 && val > 0) {
                entries.add(java.util.Map.entry(it[0] + ": " + PriceTracker.formatCoins(val) + " (" + cnt + ")", val));
            } else if (cnt > 0) {
                entries.add(java.util.Map.entry(it[0] + ": " + cnt, 0.0));
            }
        }
        entries.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        String header = "Profit Summary (" + PriceTracker.formatCoins(totalCoins) + " | " + PriceTracker.formatCoins(coinsPerHr) + "/hr): ";
        if (entries.isEmpty()) { reply(header + "No drops yet"); return; }
        StringBuilder line1 = new StringBuilder(header);
        StringBuilder line2 = new StringBuilder("Profit Summary (cont.): ");
        boolean useLine2 = false;
        for (int i = 0; i < entries.size(); i++) {
            String piece = (i == 0 ? "" : " | ") + entries.get(i).getKey();
            if (!useLine2 && line1.length() + piece.length() <= 240) {
                line1.append(piece);
            } else {
                if (!useLine2) { useLine2 = true; line2.append(entries.get(i).getKey()); }
                else if (line2.length() + 3 + entries.get(i).getKey().length() <= 240) { line2.append(" | ").append(entries.get(i).getKey()); }
            }
        }
        reply(line1.toString());
        if (useLine2) sendCmd("pc " + line2.toString());
    }

    private static double calcDropCoins() {
        double sum = 0.0;
        sum += (get("chim") + get("lschim")) * PriceTracker.get("chim");
        sum += (get("book") + get("lsbook")) * PriceTracker.get("book");
        sum += get("stick") * PriceTracker.get("stick");
        sum += get("relic") * PriceTracker.get("relic");
        sum += (get("core") + get("lscore")) * PriceTracker.get("core");
        sum += (get("wool") + get("lsshimmering")) * PriceTracker.get("wool");
        sum += (get("stinger") + get("lsstinger")) * PriceTracker.get("stinger");
        sum += (get("brain") + get("lsbrain")) * PriceTracker.get("brain");
        sum += get("dye") * PriceTracker.get("dye");
        sum += get("feather") * PriceTracker.get("feather");
        sum += get("braided") * PriceTracker.get("braided");
        sum += get("fragment") * PriceTracker.get("fragment");
        sum += get("claw") * PriceTracker.get("claw");
        sum += get("shelmet") * PriceTracker.get("shelmet");
        sum += get("plushie") * PriceTracker.get("plushie");
        sum += get("remedy") * PriceTracker.get("remedy");
        sum += get("crown") * PriceTracker.get("crown");
        sum += get("souvenir") * PriceTracker.get("souvenir");
        sum += get("urn") * PriceTracker.get("urn");
        sum += get("hilt") * PriceTracker.get("hilt");
        sum += get("myth") * PriceTracker.get("myth");
        return sum;
    }

    public static void renderHud(net.minecraft.client.gui.GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker deltaTracker) {
        if (!DianaConfig.profitOverlay) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        long totalMs = getActiveElapsedMs();
        double hrs = Math.max(1.0 / 60.0, totalMs / 3_600_000.0);
        double totalCoins = get("coins") + calcDropCoins();
        double coinsPerHr = totalCoins / hrs;
        int x = DianaConfig.hudX;
        int y = DianaConfig.hudY + (LootshareTracker.isOverlayVisible() ? 48 : 0);
        graphics.text(mc.font, "§6§lProfit: §e" + PriceTracker.formatCoins(totalCoins) + " §7(§a" + PriceTracker.formatCoins(coinsPerHr) + "/hr§7)", x, y, 0xFFFFFFFF, true);
        y += 11;

        java.util.List<java.util.Map.Entry<String, Double>> entries = new java.util.ArrayList<>();
        double dug = get("coins");
        if (dug > 0) entries.add(java.util.Map.entry("§7Dug Coins: §e" + PriceTracker.formatCoins(dug), dug));
        Object[][] items = {
            {"Chims", get("chim") + get("lschim"), PriceTracker.get("chim")},
            {"Looting VII", get("book") + get("lsbook"), PriceTracker.get("book")},
            {"Dyes", get("dye"), PriceTracker.get("dye")},
            {"Braided", get("braided"), PriceTracker.get("braided")},
            {"Cores", get("core") + get("lscore"), PriceTracker.get("core")},
            {"Wool", get("wool") + get("lsshimmering"), PriceTracker.get("wool")},
            {"Relics", get("relic"), PriceTracker.get("relic")},
            {"Stingers", get("stinger") + get("lsstinger"), PriceTracker.get("stinger")},
            {"Brain Food", get("brain") + get("lsbrain"), PriceTracker.get("brain")},
            {"Sticks", get("stick"), PriceTracker.get("stick")},
            {"Crowns", get("crown"), PriceTracker.get("crown")},
            {"Myth", get("myth"), PriceTracker.get("myth")},
            {"Feathers", get("feather"), PriceTracker.get("feather")},
            {"Shelmets", get("shelmet"), PriceTracker.get("shelmet")},
            {"Souvenirs", get("souvenir"), PriceTracker.get("souvenir")},
            {"Urns", get("urn"), PriceTracker.get("urn")},
            {"Plushies", get("plushie"), PriceTracker.get("plushie")},
            {"Remedies", get("remedy"), PriceTracker.get("remedy")},
            {"Hilts", get("hilt"), PriceTracker.get("hilt")},
            {"Frags", get("fragment"), PriceTracker.get("fragment")},
            {"E-Gold Blocks", get("egoldblock"), PriceTracker.get("egoldblock")},
            {"E-Gold", get("egold"), PriceTracker.get("egold")},
            {"E-Claws", get("eclaw"), PriceTracker.get("eclaw")},
            {"Claws", get("claw"), PriceTracker.get("claw")}
        };
        for (Object[] it : items) {
            int cnt = (int) it[1];
            double val = cnt * (double) it[2];
            if (cnt > 0 && val > 0) {
                entries.add(java.util.Map.entry("§7" + it[0] + ": §e" + PriceTracker.formatCoins(val) + " §8(" + cnt + ")", val));
            }
        }
        entries.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        for (var e : entries) {
            graphics.text(mc.font, e.getKey(), x, y, 0xFFFFFFFF, true);
            y += 10;
        }
    }

    public static void tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (mc.level == null || mc.player == null) { lastTickMs = now; return; }
        if (++hubCheckTicks >= 20) { hubCheckTicks = 0; inHubArea = checkInHub(mc); }
        double px = mc.player.getX(), pz = mc.player.getZ();
        float yaw = mc.player.getYRot(), pitch = mc.player.getXRot();
        if (Double.isNaN(lastPlayerX) || Math.abs(px - lastPlayerX) > 0.05 || Math.abs(pz - lastPlayerZ) > 0.05 || Math.abs(yaw - lastYaw) > 0.5f || Math.abs(pitch - lastPitch) > 0.5f) {
            lastActiveTime = now;
            lastPlayerX = px; lastPlayerZ = pz; lastYaw = yaw; lastPitch = pitch;
        }
        if (lastTickMs > 0L && (now - lastTickMs) < 2000L && inHubArea && (now - lastActiveTime) < 20_000L) {
            savedElapsedMs += (now - lastTickMs);
        }
        lastTickMs = now;
        ticksSinceSample++;
        if (now - lastSaveTime >= 60_000L && !COUNTS.isEmpty()) saveStats();
        PriceTracker.refreshIfNeeded();
        if (lastTpsSampleTime == 0L) {
            lastTpsSampleTime = now;
        } else if (now - lastTpsSampleTime >= 2000L) {
            double elapsedSec = (now - lastTpsSampleTime) / 1000.0;
            estimatedTps = Math.min(20.0, ticksSinceSample / elapsedSec);
            ticksSinceSample = 0;
            lastTpsSampleTime = now;
        }
    }

    public static void onChatMessage(String raw) {
        String clean = raw.replaceAll("§.", "").trim();
        String lower = clean.toLowerCase();

        if (lower.contains("you dug out a griffin burrow") || lower.contains("you finished the griffin burrow chain")) {
            inc("burrows");
            incSince("inq"); incSince("king"); incSince("manti"); incSince("sphinx");
        }
        if (lower.contains("you dug out a griffin feather")) { inc("feather"); lastBurrowFeatherTime = System.currentTimeMillis(); saveStats(); }
        else if (lower.contains("you dug out a")) {
            inc("mobs");
            if (lower.contains("inquisitor")) { inc("inq"); resetSince("inq"); incSince("chim"); incSince("chimls"); }
            else if (lower.contains("king minos")) { inc("king"); resetSince("king"); incSince("wool"); incSince("woolls"); }
            else if (lower.contains("manticore")) { inc("manti"); resetSince("manti"); incSince("core"); incSince("corels"); }
            else if (lower.contains("sphinx")) { inc("sphinx"); resetSince("sphinx"); incSince("looting"); incSince("lootingls"); }
            else if (lower.contains("minotaur")) { incSince("stick"); }
            else if (lower.contains("champion")) { incSince("relic"); }
        }

        if (clean.startsWith("[Sacks]") && clean.contains("+")) {
            Matcher sm = Pattern.compile("\\+([0-9,]+)\\s+(Enchanted Ancient Claw|Ancient Claw|Enchanted Gold Block|Enchanted Gold|Mythos Fragment|Braided Griffin Feather)", Pattern.CASE_INSENSITIVE).matcher(clean);
            boolean hitSack = false;
            while (sm.find()) {
                int qty = Integer.parseInt(sm.group(1).replace(",", ""));
                String it = sm.group(2).toLowerCase();
                if (it.contains("gold block")) add("egoldblock", qty);
                else if (it.contains("enchanted gold")) add("egold", qty);
                else if (it.contains("enchanted")) add("eclaw", qty);
                else if (it.contains("claw")) add("claw", qty);
                else if (it.contains("braided")) add("braided", qty);
                else if (it.contains("fragment")) add("fragment", qty);
                hitSack = true;
            }
            if (hitSack) saveStats();
        }
        boolean isDrop = clean.startsWith("RARE DROP!") || clean.startsWith("LOOT SHARE!");
        boolean isLs = clean.startsWith("LOOT SHARE!");
        if (lower.contains("you dug out a")) saveStats();
        if (isDrop) {
            double dropMfVal = 0.0;
            Matcher mf = MF_PATTERN.matcher(clean);
            if (mf.find()) {
                try {
                    dropMfVal = Double.parseDouble(mf.group(1).replace(",", ""));
                } catch (Exception ignored) {}
            }
            if (dropMfVal <= 0.0) {
                String tabMf = readTabMagicFind(Minecraft.getInstance());
                if (tabMf != null) {
                    try { dropMfVal = Double.parseDouble(tabMf.replace("✯", "").replace(",", "").trim()); } catch (Exception ignored) {}
                }
            }
            if (dropMfVal > highestMf) highestMf = dropMfVal;
            if (lower.contains("chimera")) { if (dropMfVal > DROP_MF.getOrDefault("Chimera", 0.0)) DROP_MF.put("Chimera", dropMfVal); if (isLs) { inc("lschim"); resetSince("chimls"); } else { inc("chim"); resetSince("chim"); } }
            else if (lower.contains("looting vii") || lower.contains("looting 7") || lower.contains("looting v")) { if (dropMfVal > DROP_MF.getOrDefault("Looting VII", 0.0)) DROP_MF.put("Looting VII", dropMfVal); if (isLs) { inc("lsbook"); resetSince("lootingls"); } else { inc("book"); resetSince("looting"); } }
            else if (lower.contains("daedalus stick")) { inc("stick"); resetSince("stick"); }
            else if (lower.contains("minos relic")) { if (dropMfVal > DROP_MF.getOrDefault("Relic", 0.0)) DROP_MF.put("Relic", dropMfVal); inc("relic"); resetSince("relic"); }
            else if (lower.contains("manti-core")) { if (dropMfVal > DROP_MF.getOrDefault("Manti-core", 0.0)) DROP_MF.put("Manti-core", dropMfVal); if (isLs) { inc("lscore"); resetSince("corels"); } else { inc("core"); resetSince("core"); } }
            else if (lower.contains("shimmering wool")) { if (dropMfVal > DROP_MF.getOrDefault("Wool", 0.0)) DROP_MF.put("Wool", dropMfVal); if (isLs) { inc("lsshimmering"); resetSince("woolls"); } else { inc("wool"); resetSince("wool"); } }
            else if (lower.contains("fated stinger") || lower.contains("fateful stinger")) { if (dropMfVal > DROP_MF.getOrDefault("Stinger", 0.0)) DROP_MF.put("Stinger", dropMfVal); inc(isLs ? "lsstinger" : "stinger"); }
            else if (lower.contains("brain food")) { inc(isLs ? "lsbrain" : "brain"); }
            else if (lower.contains("mythological dye")) { if (dropMfVal > DROP_MF.getOrDefault("Dye", 0.0)) DROP_MF.put("Dye", dropMfVal); inc("dye"); }
            else if (lower.contains("dwarf turtle shelmet")) { inc("shelmet"); }
            else if (lower.contains("crochet tiger plushie")) { inc("plushie"); }
            else if (lower.contains("antique remedies")) { inc("remedy"); }
            else if (lower.contains("crown of greed")) { inc("crown"); }
            else if (lower.contains("washed-up souvenir")) { inc("souvenir"); }
            else if (lower.contains("cretan urn")) { inc("urn"); }
            else if (lower.contains("hilt of revelations")) { inc("hilt"); }
            else if (lower.contains("myth the fish")) { inc("myth"); }
        }
        if (isDrop) saveStats();
        if (lower.contains("dug out") && lower.contains("coins")) {
            Matcher cm = Pattern.compile("([0-9,]+)\\s*coins", Pattern.CASE_INSENSITIVE).matcher(clean);
            if (cm.find()) {
                try { add("coins", Integer.parseInt(cm.group(1).replace(",", ""))); } catch (Exception ignored) {}
            }
        }
        if (!DianaConfig.partyCommands) return;
        Matcher m = PARTY_MSG.matcher(clean);
        if (!m.matches()) return;

        String sender = m.group(1);
        String cmd = m.group(2).toLowerCase();
        String arg = m.group(3) != null ? m.group(3).trim() : "";

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) return;
        String self = mc.player.getName().getString();

        if (sender.equalsIgnoreCase(self)) {
            if (cmd.equals("!block") && !arg.isEmpty()) { BLOCKED.add(arg.toLowerCase()); DianaLiteMod.chatMsg("§c[DianaLite] Blocked " + arg + "."); return; }
            if (cmd.equals("!unblock") && !arg.isEmpty()) { BLOCKED.remove(arg.toLowerCase()); DianaLiteMod.chatMsg("§a[DianaLite] Unblocked " + arg + "."); return; }
            if (cmd.equals("!reset") || cmd.equals("!resetsession")) { resetSession(); reply("Session stats & profit reset."); return; }
        }
        if (BLOCKED.contains(sender.toLowerCase())) return;

        long now = System.currentTimeMillis();
        if (now - lastCommandTime < 1200L) return;

        int inqKills = get("inq") + get("lsinq");
        int kingKills = get("king") + get("kingls");
        int mantiKills = get("manti") + get("mantils");
        int sphinxKills = get("sphinx") + get("sphinxls");
        long totalMs = getActiveElapsedMs();
        double hrs = Math.max(1.0 / 60.0, totalMs / 3_600_000.0);
        double dropCoins = calcDropCoins();
        double totalCoins = get("coins") + dropCoins;
        double coinsPerHr = totalCoins / hrs;

        switch (cmd) {
            case "!w", "!warp" -> { if (DianaConfig.pcManagement) sendCmd("p warp"); }
            case "!allinv", "!allinvite" -> { if (DianaConfig.pcManagement) sendCmd("p settings allinvite"); }
            case "!transfer", "!ptme" -> {
                if (DianaConfig.pcManagement) {
                    String target = arg.isEmpty() ? sender : arg.split("\\s+")[0];
                    if (!target.equalsIgnoreCase(self)) sendCmd("p transfer " + target);
                }
            }
            case "!promote" -> { if (DianaConfig.pcManagement && !arg.isEmpty()) sendCmd("p promote " + arg.split("\\s+")[0]); }
            case "!demote" -> { if (DianaConfig.pcManagement && !arg.isEmpty()) sendCmd("p demote " + arg.split("\\s+")[0]); }

            case "!carrot" -> { if (DianaConfig.pcUtility) reply("Give me a carrot!"); }
            case "!time" -> { if (DianaConfig.pcUtility) reply("Time: " + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))); }
            case "!tps" -> { if (DianaConfig.pcUtility) reply(String.format("TPS: %.1f", estimatedTps)); }
            case "!help" -> { if (DianaConfig.pcUtility) reply("Cmds: !stats, !profit, !profit summary, !coins, !playtime, !mf, !since <type>, !inq, !king, !manti, !sphinx, !chim, !looting, !stick, !relic, !core, !wool, !reset"); }

            case "!playtime" -> {
                if (DianaConfig.pcStats) {
                    long mins = totalMs / 60000L;
                    int bHr = (int) (get("burrows") / hrs);
                    reply("Playtime: " + (mins / 60) + "h " + (mins % 60) + "m | " + get("burrows") + " Burrows (" + bHr + "/hr)");
                }
            }
            case "!mf", "!magicfind" -> {
                if (DianaConfig.pcStats) {
                    String liveMf = readTabMagicFind(mc);
                    StringBuilder sb = new StringBuilder(liveMf != null ? "Magic Find: " + liveMf : "Magic Find");
                    if (DROP_MF.isEmpty()) {
                        sb.append(" | Elusive Drops: None yet");
                    } else {
                        String[] order = {"Chimera", "Looting VII", "Manti-core", "Wool", "Stinger", "Relic", "Dye"};
                        for (String k : order) {
                            Double v = DROP_MF.get(k);
                            if (v != null && v > 0) {
                                String fmt = (v == Math.floor(v)) ? String.valueOf(v.intValue()) : String.valueOf(v);
                                sb.append(" | ").append(k).append(": +").append(fmt).append("%");
                            }
                        }
                    }
                    reply(sb.toString());
                }
            }
            case "!burrow", "!burrows" -> { if (DianaConfig.pcStats) reply("Burrows: " + get("burrows") + " (" + (int) (get("burrows") / hrs) + "/hr)"); }
            case "!mob", "!mobs" -> { if (DianaConfig.pcStats) reply("Mobs: " + get("mobs") + " (" + (int) (get("mobs") / hrs) + "/hr)"); }
            case "!profit", "!profits" -> { if (!DianaConfig.pcStats) break; if (arg.equalsIgnoreCase("summary") || arg.equalsIgnoreCase("breakdown")) sendProfitSummary(totalCoins, coinsPerHr); else reply(buildProfitSummary(totalCoins, coinsPerHr)); }
            case "!coin", "!coins" -> {
                if (DianaConfig.pcStats) reply("Profit: " + PriceTracker.formatCoins(totalCoins) + " (" + PriceTracker.formatCoins(coinsPerHr) + "/hr) | Dug: " + PriceTracker.formatCoins(get("coins")) + " + Drops: " + PriceTracker.formatCoins(dropCoins));
            }
            case "!stat", "!stats", "!sessionstat", "!sessionstats" -> {
                if (DianaConfig.pcStats) reply("Profit: " + PriceTracker.formatCoins(totalCoins) + " (" + PriceTracker.formatCoins(coinsPerHr) + "/hr) | Burrows: " + get("burrows") + " | Inqs: " + get("inq") + " | Sphinx: " + get("sphinx") + " | Chims: " + (get("chim") + get("lschim")) + " | Looting VII: " + (get("book") + get("lsbook")) + " | Sticks: " + get("stick") + " | Relics: " + get("relic"));
            }

            case "!since" -> {
                if (!DianaConfig.pcSince) return;
                switch (arg.toLowerCase()) {
                    case "chim", "chimera" -> reply("Inquisitors since Chimera: " + getSince("chim"));
                    case "chimls", "lschim" -> reply("Inquisitors since LS Chimera: " + getSince("chimls"));
                    case "looting", "looting7", "book" -> reply("Sphinxes since Looting VII: " + getSince("looting"));
                    case "lootingls", "lslooting", "bookls" -> reply("Sphinxes since LS Looting VII: " + getSince("lootingls"));
                    case "relic" -> reply("Champions since Relic: " + getSince("relic"));
                    case "stick" -> reply("Minotaurs since Stick: " + getSince("stick"));
                    case "inq", "inquisitor" -> reply("Burrows since Inquisitor: " + getSince("inq"));
                    case "king" -> reply("Burrows since King Minos: " + getSince("king"));
                    case "manti", "manticore" -> reply("Burrows since Manticore: " + getSince("manti"));
                    case "sphinx" -> reply("Burrows since Sphinx: " + getSince("sphinx"));
                    case "core" -> reply("Manticores since Manti-core: " + getSince("core"));
                    case "corels", "lscore" -> reply("Manticores since LS Manti-core: " + getSince("corels"));
                    case "wool" -> reply("King Minos since Shimmering Wool: " + getSince("wool"));
                    case "woolls", "lsshimmering" -> reply("King Minos since LS Shimmering Wool: " + getSince("woolls"));
                    default -> reply("Usage: !since <chim|chimls|looting|lootingls|relic|stick|inq|king|manti|sphinx|core|corels|wool|woolls>");
                }
            }

            case "!inq", "!inqs", "!inquis", "!inquisitor" -> { if (DianaConfig.pcMobs) reply(mobStats("Inquisitors", "inq", "lsinq", "inq")); }
            case "!inqls", "!lsinq", "!lsinqs", "!inqsls" -> { if (DianaConfig.pcMobs) reply("LS Inquisitors: " + get("lsinq")); }
            case "!king", "!kings" -> { if (DianaConfig.pcMobs) reply(mobStats("King Minos", "king", "kingls", "king")); }
            case "!kingls", "!kingsls" -> { if (DianaConfig.pcMobs) reply("LS King Minos: " + get("kingls")); }
            case "!manti", "!manticore", "!mantis" -> { if (DianaConfig.pcMobs) reply(mobStats("Manticores", "manti", "mantils", "manti")); }
            case "!mantils", "!manticorels", "!lsmanticore" -> { if (DianaConfig.pcMobs) reply("LS Manticores: " + get("mantils")); }
            case "!sphinx", "!sphinxs" -> { if (DianaConfig.pcMobs) reply(mobStats("Sphinxes", "sphinx", "sphinxls", "sphinx")); }
            case "!sphinxls", "!lssphinx", "!sphinxsls" -> { if (DianaConfig.pcMobs) reply("LS Sphinxes: " + get("sphinxls")); }

            case "!chim", "!chimera", "!chims" -> { if (DianaConfig.pcDrops) reply(dropStats("Chimeras", "chim", "lschim", inqKills, "Inqs", "chim")); }
            case "!chimls", "!lschim", "!chimerals" -> { if (DianaConfig.pcDrops) reply("LS Chimeras: " + get("lschim") + " | Since: " + getSince("chimls") + " Inqs"); }
            case "!book", "!books", "!looting", "!looting7", "!lootingvii" -> { if (DianaConfig.pcDrops) reply(dropStats("Looting VII", "book", "lsbook", sphinxKills, "Sphinxes", "looting")); }
            case "!bookls", "!lsbook", "!lootingls", "!looting7ls", "!lslooting", "!lslooting7" -> { if (DianaConfig.pcDrops) reply("LS Looting VII: " + get("lsbook") + " | Since: " + getSince("lootingls") + " Sphinxes"); }
            case "!stick", "!sticks" -> { if (DianaConfig.pcDrops) reply(dropStats("Daedalus Sticks", "stick", null, 0, "Minotaurs", "stick")); }
            case "!relic", "!relics" -> { if (DianaConfig.pcDrops) reply(dropStats("Minos Relics", "relic", null, 0, "Champions", "relic")); }
            case "!core" -> { if (DianaConfig.pcDrops) reply(dropStats("Manti-cores", "core", "lscore", mantiKills, "Manticores", "core")); }
            case "!corels", "!lscore" -> { if (DianaConfig.pcDrops) reply("LS Manti-cores: " + get("lscore") + " | Since: " + getSince("corels") + " Manticores"); }
            case "!wool", "!shimmering", "!shimmeringwool" -> { if (DianaConfig.pcDrops) reply(dropStats("Shimmering Wool", "wool", "lsshimmering", kingKills, "King Minos", "wool")); }
            case "!woolls", "!lsshimmering" -> { if (DianaConfig.pcDrops) reply("LS Shimmering Wool: " + get("lsshimmering") + " | Since: " + getSince("woolls") + " King Minos"); }
            case "!stinger", "!fatefulstinger" -> { if (DianaConfig.pcDrops) reply(dropStats("Fated Stingers", "stinger", "lsstinger", mantiKills, "Manticores", null)); }
            case "!stingerls", "!lsstinger" -> { if (DianaConfig.pcDrops) reply("LS Fated Stingers: " + get("lsstinger")); }
            case "!brain", "!brainfood", "!food" -> { if (DianaConfig.pcDrops) reply(dropStats("Brain Food", "brain", "lsbrain", sphinxKills, "Sphinxes", null)); }
            case "!brainfoodls", "!lsbrain", "!foodls" -> { if (DianaConfig.pcDrops) reply("LS Brain Food: " + get("lsbrain")); }
            case "!frag", "!fragment", "!fragments", "!mythosfragment" -> { if (DianaConfig.pcDrops) reply("Mythos Fragments: " + get("fragment") + " (~" + PriceTracker.formatCoins(get("fragment") * PriceTracker.get("fragment")) + ")"); }
            case "!braided", "!braidedfeather" -> { if (DianaConfig.pcDrops) reply("Braided Feathers: " + get("braided") + " (~" + PriceTracker.formatCoins(get("braided") * PriceTracker.get("braided")) + ")"); }
            case "!feather", "!feathers" -> { if (DianaConfig.pcDrops) reply("Griffin Feathers: " + get("feather") + " (~" + PriceTracker.formatCoins(get("feather") * PriceTracker.get("feather")) + ")"); }
            case "!claw", "!claws", "!ancientclaw", "!ancientclaws" -> { if (DianaConfig.pcDrops) reply("Ancient Claws: " + get("claw") + " (~" + PriceTracker.formatCoins(get("claw") * PriceTracker.get("claw")) + ")"); }
            case "!dye", "!dyes" -> { if (DianaConfig.pcDrops) reply("Mythological Dyes: " + get("dye")); }
            case "!shelmet", "!dwarf", "!turtle" -> { if (DianaConfig.pcDrops) reply("Dwarf Turtle Shelmets: " + get("shelmet")); }
            case "!plushie", "!tiger" -> { if (DianaConfig.pcDrops) reply("Crochet Tiger Plushies: " + get("plushie")); }
            case "!remedy", "!antiqueremedies" -> { if (DianaConfig.pcDrops) reply("Antique Remedies: " + get("remedy")); }
            case "!crown", "!crownofgreed", "!crowns" -> { if (DianaConfig.pcDrops) reply("Crowns of Greed: " + get("crown")); }
            case "!souvenirs" -> { if (DianaConfig.pcDrops) reply("Washed-up Souvenirs: " + get("souvenir")); }
            case "!urn", "!urns", "!cretanurn" -> { if (DianaConfig.pcDrops) reply("Cretan Urns: " + get("urn")); }
            case "!hilt" -> { if (DianaConfig.pcDrops) reply("Hilts of Revelations: " + get("hilt")); }
            case "!myth", "!myththefish" -> { if (DianaConfig.pcDrops) reply("Myth the Fish: " + get("myth")); }
        }
    }

    private static String readTabMagicFind(Minecraft mc) {
        if (mc.getConnection() == null) return null;
        for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
            if (info.getTabListDisplayName() != null) {
                String line = info.getTabListDisplayName().getString().replaceAll("§.", "").trim();
                Matcher m = Pattern.compile("(?i)(?:✯\\s*)?magic\\s*find:?\\s*\\+?([0-9.,]+)").matcher(line);
                if (m.find()) return m.group(1) + "✯";
            }
        }
        return null;
    }

    private static void reply(String text) { sendCmd("pc " + text); }

    private static void sendCmd(String command) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != null) {
            lastCommandTime = System.currentTimeMillis();
            mc.getConnection().sendCommand(command);
        }
    }
}
