package com.dianalite;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class LootshareTracker {
    private static final Pattern PARTY_LS_PATTERN = Pattern.compile(
            "^Party > (?:\\[[^\\]]+\\] )*([A-Za-z0-9_]{1,16}): .*?(?:lootshare|ls secured|ls ready|loot share).*",
            Pattern.CASE_INSENSITIVE
    );

    private static String activeMob = null;
    private static String spawner = null;
    private static long mobStartTime = 0L;
    private static long lastSentLsTime = 0L;
    private static boolean selfSentLs = false;
    private static boolean sawMobEntity = false;
    private static int tickCounter = 0;
    private static final Set<String> lootsharedPlayers = new LinkedHashSet<>();

    public static void startTrackingMob(String mobName, String mobSpawner) {
        activeMob = cleanMobName(mobName);
        spawner = mobSpawner;
        mobStartTime = System.currentTimeMillis();
        selfSentLs = false;
        sawMobEntity = false;
        lootsharedPlayers.clear();
    }

    private static void clearOverlay() {
        activeMob = null;
        spawner = null;
        sawMobEntity = false;
        lootsharedPlayers.clear();
    }

    private static String cleanMobName(String raw) {
        String lower = raw.toLowerCase();
        if (lower.contains("inquisitor")) return "Minos Inquisitor";
        if (lower.contains("king minos")) return "King Minos";
        if (lower.contains("manticore")) return "Manticore";
        if (lower.contains("sphinx")) return "Sphinx";
        return raw.replaceAll("\\(\\d+\\)", "").replace("!", "").trim();
    }

    private static boolean matchesActiveMob(String entityName) {
        if (activeMob == null) return false;
        String lower = entityName.toLowerCase();
        return switch (activeMob) {
            case "Minos Inquisitor" -> lower.contains("inquisitor");
            case "King Minos" -> lower.contains("king minos");
            case "Manticore" -> lower.contains("manticore");
            case "Sphinx" -> lower.contains("sphinx");
            default -> lower.contains(activeMob.toLowerCase());
        };
    }

    public static void onPlayerAttack(Entity target) {
        if (!DianaConfig.lootshareMessage) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) return;
        String name = target.getName().getString().toLowerCase();
        boolean isRare = name.contains("inquisitor") || name.contains("king minos") || name.contains("manticore") || name.contains("sphinx");
        if (!isRare) return;

        long now = System.currentTimeMillis();
        if (!selfSentLs && (now - lastSentLsTime) > 10_000L) {
            if (spawner != null && spawner.equalsIgnoreCase(mc.player.getName().getString())) return;
            selfSentLs = true;
            lastSentLsTime = now;
            mc.getConnection().sendCommand("pc Lootshare Secured [SBO-LS]");
            lootsharedPlayers.add(mc.player.getName().getString());
        }
    }

    public static void onChatMessage(String raw) {
        String clean = raw.replaceAll("§.", "");
        String lower = clean.toLowerCase();

        if (lower.contains("you dug out a")) {
            if (lower.contains("inquisitor") || lower.contains("king minos") || lower.contains("manticore") || lower.contains("sphinx")) {
                Minecraft mc = Minecraft.getInstance();
                String selfName = mc.player != null ? mc.player.getName().getString() : "You";
                startTrackingMob(clean, selfName);
                return;
            }
        }

        if (clean.contains("RARE DROP!") || clean.contains("LOOT SHARE!") || lower.contains("has been defeated")
                || (lower.contains("you gained") && lower.contains("mythological"))) {
            clearOverlay();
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
        if (activeMob == null) return;
        if (mc.level == null || mc.player == null || (System.currentTimeMillis() - mobStartTime) > 60_000L) {
            clearOverlay();
            return;
        }

        // Check every 10 ticks (0.5s) if the mob entity is alive or has died
        if (++tickCounter % 10 != 0) return;
        boolean foundAlive = false;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof LivingEntity living && living.isAlive() && living.getHealth() > 0f) {
                String name = entity.getName().getString();
                String custom = entity.getCustomName() != null ? entity.getCustomName().getString() : "";
                if (matchesActiveMob(name) || matchesActiveMob(custom)) {
                    foundAlive = true;
                    sawMobEntity = true;
                    break;
                }
            }
        }
        if (sawMobEntity && !foundAlive) {
            clearOverlay();
        }
    }

    public static void renderHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        if (!DianaConfig.lootshareOverlay || activeMob == null) return;
        Minecraft mc = Minecraft.getInstance();
        int x = DianaConfig.hudX, y = DianaConfig.hudY, lineHeight = 11;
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
