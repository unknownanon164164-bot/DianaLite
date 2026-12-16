package com.dianalite;

import net.minecraft.client.Minecraft;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RareDropAnnouncer {
    private static final Pattern MF_PATTERN = Pattern.compile(
            "\\(\\+([0-9.,]+)%?\\s*✯?\\s*Magic Find\\)",
            Pattern.CASE_INSENSITIVE
    );

    public static void onChatMessage(String raw) {
        if (!DianaConfig.dropAnnouncer) return;
        String clean = raw.replaceAll("§.", "").trim();
        if (!clean.startsWith("RARE DROP!") && !clean.startsWith("LOOT SHARE!")) return;

        String lower = clean.toLowerCase();
        String matchedDrop = null;
        String priceKey = null;

        if (lower.contains("chimera") && DianaConfig.announceChimera) { matchedDrop = "Chimera"; priceKey = "chim"; }
        else if ((lower.contains("looting vii") || lower.contains("looting 7")) && DianaConfig.announceLooting7) { matchedDrop = "Enchanted Book (Looting VII)"; priceKey = "book"; }
        else if (lower.contains("daedalus stick") && DianaConfig.announceDaedalusStick) { matchedDrop = "Daedalus Stick"; priceKey = "stick"; }
        else if (lower.contains("minos relic") && DianaConfig.announceMinosRelic) { matchedDrop = "Minos Relic"; priceKey = "relic"; }
        else if (lower.contains("manti-core") && DianaConfig.announceManticore) { matchedDrop = "Manti-core"; priceKey = "core"; }
        else if ((lower.contains("fated stinger") || lower.contains("fateful stinger")) && DianaConfig.announceFatedStinger) { matchedDrop = "Fated Stinger"; priceKey = "stinger"; }
        else if (lower.contains("shimmering wool") && DianaConfig.announceShimmeringWool) { matchedDrop = "Shimmering Wool"; priceKey = "wool"; }
        else if (lower.contains("brain food") && DianaConfig.announceBrainFood) { matchedDrop = "Brain Food"; priceKey = "brain"; }
        else if (lower.contains("mythological dye") && DianaConfig.announceMythologicalDye) { matchedDrop = "Mythological Dye"; priceKey = "dye"; }
        else if (lower.contains("dwarf turtle shelmet") && DianaConfig.announceShelmet) { matchedDrop = "Dwarf Turtle Shelmet"; priceKey = "shelmet"; }
        else if (lower.contains("crochet tiger plushie") && DianaConfig.announcePlushie) { matchedDrop = "Crochet Tiger Plushie"; priceKey = "plushie"; }
        else if (lower.contains("antique remedies") && DianaConfig.announceRemedies) { matchedDrop = "Antique Remedies"; priceKey = "remedy"; }
        else if (lower.contains("crown of greed") && DianaConfig.announceCrownOfGreed) { matchedDrop = "Crown of Greed"; priceKey = "crown"; }
        else if (lower.contains("washed-up souvenir") && DianaConfig.announceSouvenir) { matchedDrop = "Washed-up Souvenir"; priceKey = "souvenir"; }
        else if (lower.contains("cretan urn") && DianaConfig.announceCretanUrn) { matchedDrop = "Cretan Urn"; priceKey = "urn"; }
        else if (lower.contains("hilt of revelations") && DianaConfig.announceHilt) { matchedDrop = "Hilt of Revelations"; priceKey = "hilt"; }
        else if (lower.contains("myth the fish") && DianaConfig.announceMythTheFish) { matchedDrop = "Myth the Fish"; priceKey = "myth"; }

        if (matchedDrop == null) return;

        int dropNum = PartyCommands.getTotalDrops(priceKey) + 1;
        double val = priceKey != null ? PriceTracker.get(priceKey) : 0.0;
        String priceStr = val > 0 ? PriceTracker.formatCoins(val) : "";

        String suffix = "";
        Matcher m = MF_PATTERN.matcher(clean);
        if (m.find() && m.group(1) != null) {
            suffix = priceStr.isEmpty()
                    ? " (+" + m.group(1) + "% MF)"
                    : " (+" + m.group(1) + "% MF | " + priceStr + ")";
        } else if (!priceStr.isEmpty()) {
            suffix = " (" + priceStr + ")";
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != null) {
            mc.getConnection().sendCommand("pc RARE DROP! " + matchedDrop + " (#" + dropNum + ")" + suffix);
        }
    }
}
