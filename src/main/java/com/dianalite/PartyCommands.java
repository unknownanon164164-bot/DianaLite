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
    private static final Pattern MF_PATTERN = Pattern.compile("\\(\\+([0-9.,]+)%?\\s*✯?\\s*Magic Find\\)", Pattern.CASE_INSENSITIVE);

    private static final Map<String, Integer> COUNTS = new HashMap<>();
    private static final Map<String, Integer> SINCE = new HashMap<>();
    private static final Set<String> BLOCKED = new HashSet<>();
    private static long sessionStart = System.currentTimeMillis();
    private static long savedElapsedMs = 0L;
    private static long lastSaveTime = 0L;
    private static final Path STATS_PATH = Paths.get("config", "dianalite_stats.properties");
    private static double highestMf = 0.0;
    private static long lastCommandTime = 0L;

    private static long lastTpsSampleTime = 0L;
    private static int ticksSinceSample = 0;
    private static double estimatedTps = 20.0;

    private static void inc(String key) { COUNTS.put(key, COUNTS.getOrDefault(key, 0) + 1); }
    private static void add(String key, int amt) { COUNTS.put(key, COUNTS.getOrDefault(key, 0) + amt); }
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
            for (String k : p.stringPropertyNames()) {
                if (k.startsWith("c.")) COUNTS.put(k.substring(2), Integer.parseInt(p.getProperty(k, "0")));
                else if (k.startsWith("s.")) SINCE.put(k.substring(2), Integer.parseInt(p.getProperty(k, "0")));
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
            long totalMs = savedElapsedMs + (System.currentTimeMillis() - sessionStart);
            p.setProperty("elapsedMs", String.valueOf(Math.max(0L, totalMs)));
            p.setProperty("highestMf", String.valueOf(highestMf));
            try (OutputStream out = Files.newOutputStream(STATS_PATH)) { p.store(out, "DianaLite Persistent Session Stats"); }
            lastSaveTime = System.currentTimeMillis();
        } catch (Exception ignored) {}
    }

    public static void resetSession() {
        COUNTS.clear();
        SINCE.clear();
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

    public static void tick(Minecraft mc) {
        if (mc.level == null) return;
        ticksSinceSample++;
        long now = System.currentTimeMillis();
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
        if (lower.contains("you dug out a griffin feather")) { inc("feather"); saveStats(); }
        else if (lower.contains("you dug out a")) {
            inc("mobs");
            if (lower.contains("inquisitor")) { inc("inq"); resetSince("inq"); incSince("chim"); incSince("chimls"); }
            else if (lower.contains("king minos")) { inc("king"); resetSince("king"); incSince("wool"); incSince("woolls"); }
            else if (lower.contains("manticore")) { inc("manti"); resetSince("manti"); incSince("core"); incSince("corels"); }
            else if (lower.contains("sphinx")) { inc("sphinx"); resetSince("sphinx"); incSince("looting"); incSince("lootingls"); }
            else if (lower.contains("minotaur")) { incSince("stick"); }
            else if (lower.contains("champion")) { incSince("relic"); }
        }

        if (clean.contains("[Sacks]") && clean.contains("+")) {
            Matcher sm = Pattern.compile("\\+([0-9,]+)\\s+(Griffin Feather|Ancient Claw|Mythos Fragment|Braided Griffin Feather)", Pattern.CASE_INSENSITIVE).matcher(clean);
            boolean hitSack = false;
            while (sm.find()) {
                int qty = Integer.parseInt(sm.group(1).replace(",", ""));
                String item = sm.group(2).toLowerCase();
                if (item.contains("braided")) add("braided", qty);
                else if (item.contains("feather")) add("feather", qty);
                else if (item.contains("claw")) add("claw", qty);
                else if (item.contains("fragment")) add("fragment", qty);
                hitSack = true;
            }
            if (hitSack) saveStats();
        }
        boolean isDrop = clean.startsWith("RARE DROP!") || clean.startsWith("LOOT SHARE!");
        boolean isLs = clean.startsWith("LOOT SHARE!");
        if (lower.contains("you dug out a")) saveStats();
        if (isDrop) {
            Matcher mf = MF_PATTERN.matcher(clean);
            if (mf.find()) {
                try {
                    double val = Double.parseDouble(mf.group(1).replace(",", ""));
                    if (val > highestMf) highestMf = val;
                } catch (Exception ignored) {}
            }
            if (lower.contains("chimera")) { if (isLs) { inc("lschim"); resetSince("chimls"); } else { inc("chim"); resetSince("chim"); } }
            else if (lower.contains("looting vii") || lower.contains("looting 7") || lower.contains("looting v")) { if (isLs) { inc("lsbook"); resetSince("lootingls"); } else { inc("book"); resetSince("looting"); } }
            else if (lower.contains("daedalus stick")) { inc("stick"); resetSince("stick"); }
            else if (lower.contains("minos relic")) { inc("relic"); resetSince("relic"); }
            else if (lower.contains("manti-core")) { if (isLs) { inc("lscore"); resetSince("corels"); } else { inc("core"); resetSince("core"); } }
            else if (lower.contains("shimmering wool")) { if (isLs) { inc("lsshimmering"); resetSince("woolls"); } else { inc("wool"); resetSince("wool"); } }
            else if (lower.contains("fated stinger") || lower.contains("fateful stinger")) { inc(isLs ? "lsstinger" : "stinger"); }
            else if (lower.contains("brain food")) { inc(isLs ? "lsbrain" : "brain"); }
            else if (lower.contains("mythological dye")) { inc("dye"); }
            else if (lower.contains("braided griffin feather")) { inc("braided"); }
            else if (lower.contains("mythos fragment")) { inc("fragment"); }
            else if (lower.contains("griffin feather")) { Matcher qm = Pattern.compile("\\(x([0-9,]+)\\)", Pattern.CASE_INSENSITIVE).matcher(clean); add("feather", qm.find() ? Integer.parseInt(qm.group(1).replace(",", "")) : 1); }
            else if (lower.contains("ancient claw")) { Matcher qm = Pattern.compile("\\(x([0-9,]+)\\)", Pattern.CASE_INSENSITIVE).matcher(clean); add("claw", qm.find() ? Integer.parseInt(qm.group(1).replace(",", "")) : 1); }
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
        long totalMs = savedElapsedMs + (now - sessionStart);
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
            case "!help" -> { if (DianaConfig.pcUtility) reply("Cmds: !stats, !profit, !coins, !playtime, !mf, !since <type>, !inq, !king, !manti, !sphinx, !chim, !looting, !stick, !relic, !core, !wool, !reset"); }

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
                    if (liveMf != null) reply("Magic Find: " + liveMf + " (Peak Drop: +" + highestMf + "%)");
                    else reply("Highest Drop MF: +" + highestMf + "%");
                }
            }
            case "!burrow", "!burrows" -> { if (DianaConfig.pcStats) reply("Burrows: " + get("burrows") + " (" + (int) (get("burrows") / hrs) + "/hr)"); }
            case "!mob", "!mobs" -> { if (DianaConfig.pcStats) reply("Mobs: " + get("mobs") + " (" + (int) (get("mobs") / hrs) + "/hr)"); }
            case "!profit", "!profits" -> { if (DianaConfig.pcStats) reply(buildProfitSummary(totalCoins, coinsPerHr)); }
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
                if (line.toLowerCase().contains("magic find")) {
                    return line.replace("✯", "").replaceAll("(?i)magic find:?", "").trim();
                }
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
