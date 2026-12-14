package com.dianalite;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class LootshareTracker {
    private static final Pattern PARTY_LS_PATTERN = Pattern.compile(
            "^Party > (?:\\[.*?\\] )?([A-Za-z0-9_]{1,16}): .*?(?:lootshare|ls secured|ls ready|loot share).*",
            Pattern.CASE_INSENSITIVE
    );

    private static String activeMob = null;
    private static String spawner = null;
    private static long mobStartTime = 0L;
    private static long lastSentLsTime = 0L;
    private static boolean selfSentLs = false;
    private static final Set<String> lootsharedPlayers = new LinkedHashSet<>();

    public static void startTrackingMob(String mobName, String mobSpawner) {
        activeMob = mobName;
        spawner = mobSpawner;
        mobStartTime = System.currentTimeMillis();
        selfSentLs = false;
        lootsharedPlayers.clear();
    }

    public static void onPlayerAttack(Entity target) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) return;
        String name = target.getName().getString().toLowerCase();
        boolean isRare = name.contains("inquisitor") || name.contains("king minos") || name.contains("manticore") || name.contains("sphinx");
        if (!isRare) return;

        long now = System.currentTimeMillis();
        if (!selfSentLs && now - lastSentLsTime > 10_000L) {
            if (spawner != null && spawner.equalsIgnoreCase(mc.player.getName().getString())) return;
            selfSentLs = true;
            lastSentLsTime = now;
            mc.getConnection().sendCommand("pc Lootshare Secured");
            lootsharedPlayers.add(mc.player.getName().getString());
        }
    }

    public static void onChatMessage(String raw) {
        String clean = raw.replaceAll("§.", "");
        if (clean.contains("You dug out a Minos Inquisitor!") || clean.contains("You dug out a King Minos!")
                || clean.contains("You dug out a Manticore!") || clean.contains("You dug out a Sphinx!")) {
            Minecraft mc = Minecraft.getInstance();
            String selfName = mc.player != null ? mc.player.getName().getString() : "You";
            startTrackingMob(clean.replace("You dug out a ", "").replace("!", "").trim(), selfName);
            return;
        }
        if (clean.contains("RARE DROP!") || clean.contains("LOOT SHARE!")) {
            activeMob = null;
            lootsharedPlayers.clear();
            return;
        }
        Matcher m = PARTY_LS_PATTERN.matcher(clean);
        if (m.matches()) {
            String player = m.group(1);
            if (activeMob == null) {
                activeMob = "Rare Mob";
                spawner = "Party";
                mobStartTime = System.currentTimeMillis();
            }
            lootsharedPlayers.add(player);
        }
    }

    public static void tick(Minecraft mc) {
        if (activeMob != null && System.currentTimeMillis() - mobStartTime > 90_000L) {
            activeMob = null;
            lootsharedPlayers.clear();
        }
    }

    public static void renderHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        if (activeMob == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui().get()) return;
        int x = 10, y = 40, lineHeight = 11;
        graphics.text(mc.font, "§6§lLootshare: §e" + activeMob, x, y, 0xFFFFFFFF, true);
        y += lineHeight;
        graphics.text(mc.font, "§7Spawner: §f" + (spawner != null ? spawner : "Unknown"), x, y, 0xFFFFFFFF, true);
        y += lineHeight;
        graphics.text(mc.font, "§aReady (" + lootsharedPlayers.size() + "):", x, y, 0xFFFFFFFF, true);
        y += lineHeight;
        for (String member : lootsharedPlayers) {
            graphics.text(mc.font, " §8- §a" + member, x, y, 0xFFFFFFFF, true);
            y += lineHeight;
        }
    }
}
