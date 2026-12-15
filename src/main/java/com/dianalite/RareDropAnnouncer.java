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

        if (lower.contains("chimera") && DianaConfig.announceChimera) matchedDrop = "Chimera";
        else if ((lower.contains("looting vii") || lower.contains("looting 7")) && DianaConfig.announceLooting7) matchedDrop = "Enchanted Book (Looting VII)";
        else if (lower.contains("daedalus stick") && DianaConfig.announceDaedalusStick) matchedDrop = "Daedalus Stick";
        else if (lower.contains("minos relic") && DianaConfig.announceMinosRelic) matchedDrop = "Minos Relic";
        else if (lower.contains("manti-core") && DianaConfig.announceManticore) matchedDrop = "Manti-core";
        else if ((lower.contains("fated stinger") || lower.contains("fateful stinger")) && DianaConfig.announceFatedStinger) matchedDrop = "Fated Stinger";
        else if (lower.contains("shimmering wool") && DianaConfig.announceShimmeringWool) matchedDrop = "Shimmering Wool";
        else if (lower.contains("brain food") && DianaConfig.announceBrainFood) matchedDrop = "Brain Food";
        else if (lower.contains("mythological dye") && DianaConfig.announceMythologicalDye) matchedDrop = "Mythological Dye";
        else if (lower.contains("dwarf turtle shelmet") && DianaConfig.announceShelmet) matchedDrop = "Dwarf Turtle Shelmet";
        else if (lower.contains("crochet tiger plushie") && DianaConfig.announcePlushie) matchedDrop = "Crochet Tiger Plushie";
        else if (lower.contains("antique remedies") && DianaConfig.announceRemedies) matchedDrop = "Antique Remedies";
        else if (lower.contains("crown of greed") && DianaConfig.announceCrownOfGreed) matchedDrop = "Crown of Greed";
        else if (lower.contains("washed-up souvenir") && DianaConfig.announceSouvenir) matchedDrop = "Washed-up Souvenir";
        else if (lower.contains("cretan urn") && DianaConfig.announceCretanUrn) matchedDrop = "Cretan Urn";
        else if (lower.contains("hilt of revelations") && DianaConfig.announceHilt) matchedDrop = "Hilt of Revelations";
        else if (lower.contains("myth the fish") && DianaConfig.announceMythTheFish) matchedDrop = "Myth the Fish";

        if (matchedDrop == null) return;

        String mfSuffix = "";
        Matcher m = MF_PATTERN.matcher(clean);
        if (m.find() && m.group(1) != null) {
            mfSuffix = " (+" + m.group(1) + "% MF)";
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != null) {
            mc.getConnection().sendCommand("pc RARE DROP! " + matchedDrop + mfSuffix);
        }
    }
}
