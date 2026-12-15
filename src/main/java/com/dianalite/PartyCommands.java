package com.dianalite;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.PlayerInfo;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PartyCommands {
    private static final Pattern PARTY_MSG = Pattern.compile("^Party > (?:\\[[^\\]]+\\] )*([A-Za-z0-9_]{1,16}):\\s*(![a-zA-Z]+)(?:\\s+(.*))?$");
    private static final Pattern MF_PATTERN = Pattern.compile("\\(\\+([0-9.,]+)%?\\s*✯?\\s*Magic Find\\)", Pattern.CASE_INSENSITIVE);

    private static final Map<String, Integer> COUNTS = new HashMap<>();
    private static final Map<String, Integer> SINCE = new HashMap<>();
    private static final Set<String> BLOCKED = new HashSet<>();
    private static final long SESSION_START = System.currentTimeMillis();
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

    public static void tick(Minecraft mc) {
        if (mc.level == null) return;
        ticksSinceSample++;
        long now = System.currentTimeMillis();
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
            incSince("inq");
            incSince("king");
            incSince("manti");
         incSince("sphinx");
        }
        if (lower.contains("you dug out a")) {
            inc("mobs");
            if (lower.contains("inquisitor")) { inc("inq"); resetSince("inq"); incSince("chim"); incSince("chimls"); }
            else if (lower.contains("king minos")) { inc("king"); resetSince("king"); incSince("wool"); incSince("woolls"); }
            else if (lower.contains("manticore")) { inc("manti"); resetSince("manti"); incSince("core"); incSince("corels"); }
            else if (lower.contains("sphinx")) { inc("sphinx"); resetSince("sphinx"); incSince("looting"); incSince("lootingls"); }
            else if (lower.contains("minotaur")) { incSince("stick"); }
            else if (lower.contains("champion")) { incSince("relic"); }
        }

        boolean isDrop = clean.startsWith("RARE DROP!") || clean.startsWith("LOOT SHARE!");
        boolean isLs = clean.startsWith("LOOT SHARE!");
        if (isDrop) {
            Matcher mf = MF_PATTERN.matcher(clean);
            if (mf.find()) {
                try {
                    double val = Double.parseDouble(mf.group(1).replace(",", ""));
                    if (val > highestMf) highestMf = val;
                } catch (Exception ignored) {}
            }
            if (lower.contains("chimera")) { if (isLs) { inc("lschim"); resetSince("chimls"); } else { inc("chim"); resetSince("chim"); } }
            else if (lower.contains("daedalus stick")) { inc("stick"); resetSince("stick"); }
            else if (lower.contains("minos relic")) { inc("relic"); resetSince("relic"); }
            else if (lower.contains("manti-core")) { if (isLs) { inc("lscore"); resetSince("corels"); } else { inc("core"); resetSince("core"); } }
            else if (lower.contains("shimmering wool")) { if (isLs) { inc("lsshimmering"); resetSince("woolls"); } else { inc("wool"); resetSince("wool"); } }
            else if (lower.contains("fated stinger") || lower.contains("fateful stinger")) { inc(isLs ? "lsstinger" : "stinger"); }
            else if (lower.contains("brain food")) { inc(isLs ? "lsbrain" : "brain"); }
            else if (lower.contains("looting vii") || lower.contains("looting 7") || lower.contains("looting v")) { if (isLs) { inc("lsbook"); resetSince("lootingls"); } else { inc("book"); resetSince("looting"); } }
            else if (lower.contains("mythological dye")) { inc("dye"); }
            else if (lower.contains("griffin feather")) { inc("feather"); }
            else if (lower.contains("ancient claw")) { inc("claw"); }
            else if (lower.contains("dwarf turtle shelmet")) { inc("shelmet"); }
            else if (lower.contains("crochet tiger plushie")) { inc("plushie"); }
            else if (lower.contains("antique remedies")) { inc("remedy"); }
            else if (lower.contains("crown of greed")) { inc("crown"); }
            else if (lower.contains("washed-up souvenir")) { inc("souvenir"); }
            else if (lower.contains("cretan urn")) { inc("urn"); }
            else if (lower.contains("hilt of revelations")) { inc("hilt"); }
            else if (lower.contains("myth the fish")) { inc("myth"); }
        }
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
        }
        if (BLOCKED.contains(sender.toLowerCase())) return;

        long now = System.currentTimeMillis();
        if (now - lastCommandTime < 1200L) return;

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
            case "!help" -> { if (DianaConfig.pcUtility) reply("Party Cmds: !w, !allinv, !transfer, !promote, !demote, !time, !tps, !playtime, !stats, !since <type>, !chim, !stick, !relic, !inq, !king, !manti, !sphinx, !core, !wool, !looting"); }

            case "!playtime" -> {
                if (DianaConfig.pcStats) {
                    long mins = (System.currentTimeMillis() - SESSION_START) / 60000L;
                    reply("Session Playtime: " + (mins / 60) + "h " + (mins % 60) + "m");
                }
            }
            case "!mf", "!magicfind" -> {
                if (DianaConfig.pcStats) {
                    String liveMf = readTabMagicFind(mc);
                    if (liveMf != null) reply("Magic Find: " + liveMf + " (Peak Drop: +" + highestMf + "%)");
                    else reply("Highest Drop MF: +" + highestMf + "%");
                }
            }
            case "!burrow", "!burrows" -> { if (DianaConfig.pcStats) reply("Burrows: " + get("burrows")); }
            case "!mob", "!mobs" -> { if (DianaConfig.pcStats) reply("Mobs: " + get("mobs")); }
            case "!coin", "!coins" -> { if (DianaConfig.pcStats) reply("Coins Dug: " + get("coins")); }
            case "!stat", "!stats", "!sessionstat", "!sessionstats", "!profit", "!profits" -> {
                if (DianaConfig.pcStats) reply("Stats: " + get("burrows") + " Burrows | " + get("mobs") + " Mobs | " + get("inq") + " Inqs | " + get("chim") + " Chims | " + get("stick") + " Sticks | " + get("relic") + " Relics | " + get("core") + " Cores | " + get("wool") + " Wool");
            }

            case "!since" -> {
                if (!DianaConfig.pcSince) return;
                switch (arg.toLowerCase()) {
                    case "chim", "chimera" -> reply("Inquisitors since Chimera: " + getSince("chim"));
                    case "chimls", "lschim" -> reply("Inquisitors since LS Chimera: " + getSince("chimls"));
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
                    case "looting", "looting7", "book" -> reply("Sphinxes since Looting VII: " + getSince("looting"));
                    case "lootingls", "lslooting", "bookls" -> reply("Sphinxes since LS Looting VII: " + getSince("lootingls"));
                    default -> reply("Usage: !since <chim|chimls|relic|stick|inq|king|manti|sphinx|core|corels|wool|woolls|looting|lootingls>");
                }
            }

            case "!inq", "!inqs", "!inquis", "!inquisitor" -> { if (DianaConfig.pcMobs) reply("Inquisitors: " + get("inq") + " (LS: " + get("lsinq") + ")"); }
            case "!inqls", "!lsinq", "!lsinqs", "!inqsls" -> { if (DianaConfig.pcMobs) reply("LS Inquisitors: " + get("lsinq")); }
            case "!king", "!kings" -> { if (DianaConfig.pcMobs) reply("King Minos: " + get("king") + " (LS: " + get("kingls") + ")"); }
            case "!kingls", "!kingsls" -> { if (DianaConfig.pcMobs) reply("LS King Minos: " + get("kingls")); }
            case "!manti", "!manticore", "!mantis" -> { if (DianaConfig.pcMobs) reply("Manticores: " + get("manti") + " (LS: " + get("mantils") + ")"); }
            case "!mantils", "!manticorels", "!lsmanticore" -> { if (DianaConfig.pcMobs) reply("LS Manticores: " + get("mantils")); }
            case "!sphinx", "!sphinxs" -> { if (DianaConfig.pcMobs) reply("Sphinxes: " + get("sphinx") + " (LS: " + get("sphinxls") + ")"); }
            case "!sphinxls", "!lssphinx", "!sphinxsls" -> { if (DianaConfig.pcMobs) reply("LS Sphinxes: " + get("sphinxls")); }

            case "!chim", "!chimera", "!chims" -> { if (DianaConfig.pcDrops) reply("Chimeras: " + get("chim")); }
            case "!chimls", "!lschim", "!chimerals" -> { if (DianaConfig.pcDrops) reply("LS Chimeras: " + get("lschim")); }
            case "!stick", "!sticks" -> { if (DianaConfig.pcDrops) reply("Daedalus Sticks: " + get("stick")); }
            case "!relic", "!relics" -> { if (DianaConfig.pcDrops) reply("Minos Relics: " + get("relic")); }
            case "!feather", "!feathers" -> { if (DianaConfig.pcDrops) reply("Griffin Feathers: " + get("feather")); }
            case "!core" -> { if (DianaConfig.pcDrops) reply("Manti-cores: " + get("core")); }
            case "!corels", "!lscore" -> { if (DianaConfig.pcDrops) reply("LS Manti-cores: " + get("lscore")); }
            case "!stinger", "!fatefulstinger" -> { if (DianaConfig.pcDrops) reply("Fated Stingers: " + get("stinger")); }
            case "!stingerls", "!lsstinger" -> { if (DianaConfig.pcDrops) reply("LS Fated Stingers: " + get("lsstinger")); }
            case "!wool", "!shimmering", "!shimmeringwool" -> { if (DianaConfig.pcDrops) reply("Shimmering Wool: " + get("wool")); }
            case "!woolls", "!lsshimmering" -> { if (DianaConfig.pcDrops) reply("LS Shimmering Wool: " + get("lsshimmering")); }
            case "!brain", "!brainfood", "!food" -> { if (DianaConfig.pcDrops) reply("Brain Food: " + get("brain")); }
            case "!brainfoodls", "!lsbrain", "!foodls" -> { if (DianaConfig.pcDrops) reply("LS Brain Food: " + get("lsbrain")); }
            case "!book", "!books", "!looting", "!looting7", "!lootingvii" -> { if (DianaConfig.pcDrops) reply("Looting VII: " + get("book")); }
            case "!bookls", "!lsbook", "!lootingls", "!looting7ls", "!lslooting", "!lslooting7" -> { if (DianaConfig.pcDrops) reply("LS Looting VII: " + get("lsbook")); }
            case "!dye", "!dyes" -> { if (DianaConfig.pcDrops) reply("Mythological Dyes: " + get("dye")); }
            case "!shelmet", "!dwarf", "!turtle" -> { if (DianaConfig.pcDrops) reply("Dwarf Turtle Shelmets: " + get("shelmet")); }
            case "!plushie", "!tiger" -> { if (DianaConfig.pcDrops) reply("Crochet Tiger Plushies: " + get("plushie")); }
            case "!remedy", "!antiqueremedies" -> { if (DianaConfig.pcDrops) reply("Antique Remedies: " + get("remedy")); }
            case "!crown", "!crownofgreed", "!crowns" -> { if (DianaConfig.pcDrops) reply("Crowns of Greed: " + get("crown")); }
            case "!souvenirs" -> { if (DianaConfig.pcDrops) reply("Washed-up Souvenirs: " + get("souvenir")); }
            case "!urn", "!urns", "!cretanurn" -> { if (DianaConfig.pcDrops) reply("Cretan Urns: " + get("urn")); }
            case "!hilt" -> { if (DianaConfig.pcDrops) reply("Hilts of Revelations: " + get("hilt")); }
            case "!myth", "!myththefish" -> { if (DianaConfig.pcDrops) reply("Myth the Fish: " + get("myth")); }
            case "!claw", "!claws", "!ancientclaw", "!ancientclaws" -> { if (DianaConfig.pcDrops) reply("Ancient Claws: " + get("claw")); }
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
