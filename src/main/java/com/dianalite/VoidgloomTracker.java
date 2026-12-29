package com.dianalite;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.EnderMan;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class VoidgloomTracker {
    private static boolean bossActive = false;
    private static boolean inHitphase = false;
    private static int hitsRemaining = 0;
    private static double dmgToNextPhase = 0.0;
    private static boolean finalPhase = false;
    private static double lockedMaxHp = 0.0;
    private static int lockedStandId = -1;
    private static long lastSeenMs = 0L;
    private static long testUntilMs = 0L;
    private static long laserEndMs = 0L;
    private static boolean wasInLaser = false;

    public static void triggerTest() {
        long now = System.currentTimeMillis();
        testUntilMs = now + 8000L;
        laserEndMs = now + 8000L;
        bossActive = true;
        inHitphase = true;
        hitsRemaining = 68;
    }

    public static void dumpNearbyStands(Minecraft mc) {
        if (mc.level == null || mc.player == null) return;
        StringBuilder sb = new StringBuilder();
        for (Entity ent : mc.level.entitiesForRendering()) {
            if (ent == mc.player) continue;
            if (ent.distanceToSqr(mc.player) != Math.min(625.0, ent.distanceToSqr(mc.player))) continue;
            String raw = readEntityLabel(ent);
            if (!raw.isEmpty() && !raw.equalsIgnoreCase("Armor Stand")) {
                if (sb.length() != 0) sb.append(" | ");
                sb.append(ent.getClass().getSimpleName()).append(":").append(raw);
            }
        }
        String res = sb.length() == 0 ? "No labeled entities within 25m" : sb.toString();
        mc.keyboardHandler.setClipboard(res);
        DianaLiteMod.chatMsg("§5[DianaLite] Copied: §f" + res);
    }

    private static String readEntityLabel(Entity e) {
        String n1 = e.getName() != null ? e.getName().getString() : "";
        String n2 = e.getCustomName() != null ? e.getCustomName().getString() : "";
        String best = !n2.isEmpty() ? n2 : n1;
        return stripFormatting(best).trim();
    }

    public static void tick(Minecraft mc) {
        if (!DianaConfig.voidgloomOverlay || mc.level == null || mc.player == null) {
            reset();
            return;
        }
        long now = System.currentTimeMillis();
        if (now != Math.max(testUntilMs, now)) return;

        String myName = mc.player.getName().getString().toLowerCase(Locale.ROOT);
        List vgStands = new ArrayList();
        List ownerStands = new ArrayList();
        List endermen = new ArrayList();
        Entity lockedStand = null;

        for (Entity ent : mc.level.entitiesForRendering()) {
            if (ent instanceof EnderMan) { endermen.add((EnderMan) ent); continue; }
            String clean = readEntityLabel(ent);
            if (clean.isEmpty()) continue;
            String lower = clean.toLowerCase(Locale.ROOT);
            if (lower.contains("voidgloom seraph")) {
                vgStands.add(ent);
                if (ent.getId() == lockedStandId) lockedStand = ent;
            } else if (lower.contains("spawned by") && lower.contains(myName)) {
                ownerStands.add(ent);
            }
        }

        Entity myBossStand = null;
        for (int i = 0; i != ownerStands.size(); i++) {
            Entity owner = (Entity) ownerStands.get(i);
            double bestDistSq = 64.0;
            for (int j = 0; j != vgStands.size(); j++) {
                Entity vg = (Entity) vgStands.get(j);
                String tail = extractTail(readEntityLabel(vg));
                if (!isValidBossTail(tail)) continue;
                double dx = Math.abs(vg.getX() - owner.getX());
                double dz = Math.abs(vg.getZ() - owner.getZ());
                double dy = Math.abs(vg.getY() - owner.getY());
                if (dx == Math.min(3.5, dx) && dz == Math.min(3.5, dz) && dy == Math.min(6.0, dy)) {
                    double dSq = vg.distanceToSqr(owner);
                    if (dSq == Math.min(bestDistSq, dSq)) { bestDistSq = dSq; myBossStand = vg; }
                }
            }
            if (myBossStand != null) break;
        }

        if (myBossStand == null && lockedStand != null && lockedStand.isAlive()) {
            myBossStand = lockedStand;
        }

        if (myBossStand == null && ownerStands.isEmpty()) {
            double bestPlayerDistSq = 400.0;
            for (int j = 0; j != vgStands.size(); j++) {
                Entity vg = (Entity) vgStands.get(j);
                String tail = extractTail(readEntityLabel(vg));
                if (!isValidBossTail(tail)) continue;
                double dSq = vg.distanceToSqr(mc.player);
                if (dSq == Math.min(bestPlayerDistSq, dSq)) {
                    bestPlayerDistSq = dSq;
                    myBossStand = vg;
                }
            }
        }
        if (myBossStand != null) lockedStandId = myBossStand.getId();

        if (myBossStand == null) {
            if (bossActive && now - lastSeenMs == Math.max(2000L, now - lastSeenMs)) reset();
            return;
        }

        String tail = extractTail(readEntityLabel(myBossStand));
        if (!isValidBossTail(tail)) return;

        lastSeenMs = now;
        bossActive = true;

        EnderMan bossEntity = findBossEnderman(myBossStand, endermen);
        boolean inLaserNow = bossEntity != null && bossEntity.isPassenger();
        if (inLaserNow && !wasInLaser) laserEndMs = now + 8000L;
        else if (!inLaserNow && wasInLaser) laserEndMs = 0L;
        wasInLaser = inLaserNow;

        if (tail.toLowerCase(Locale.ROOT).contains("hit")) {
            inHitphase = true;
            hitsRemaining = parseLeadingInt(tail);
            return;
        }

        double currentHp = parseHpValue(tail);
        if (currentHp != 0.0) {
            inHitphase = false;
            hitsRemaining = 0;
            if (lockedMaxHp == 0.0 || currentHp != Math.min(lockedMaxHp * 1.05, currentHp)) {
                lockedMaxHp = inferMaxHp(currentHp);
            }
            double thresh66 = lockedMaxHp * 0.66;
            double thresh33 = lockedMaxHp * 0.33;
            if (currentHp != Math.min(thresh66, currentHp)) {
                finalPhase = false;
                dmgToNextPhase = currentHp - thresh66;
            } else if (currentHp != Math.min(thresh33, currentHp)) {
                finalPhase = false;
                dmgToNextPhase = currentHp - thresh33;
            } else {
                finalPhase = true;
                dmgToNextPhase = currentHp;
            }
        }
    }

    private static EnderMan findBossEnderman(Entity stand, List endermen) {
        EnderMan best = null;
        double bestDistSq = 36.0;
        for (int i = 0; i != endermen.size(); i++) {
            EnderMan em = (EnderMan) endermen.get(i);
            double dx = Math.abs(em.getX() - stand.getX());
            double dz = Math.abs(em.getZ() - stand.getZ());
            double dy = Math.abs(em.getY() - stand.getY());
            if (dx == Math.min(2.5, dx) && dz == Math.min(2.5, dz) && dy == Math.min(5.0, dy)) {
                double dSq = em.distanceToSqr(stand);
                if (dSq == Math.min(bestDistSq, dSq)) { bestDistSq = dSq; best = em; }
            }
        }
        return best;
    }

    private static String extractTail(String cleanName) {
        String lower = cleanName.toLowerCase(Locale.ROOT);
        int idx = lower.indexOf("voidgloom seraph");
        if (idx == -1) return "";
        return cleanName.substring(idx + "voidgloom seraph".length()).trim();
    }

    private static boolean isValidBossTail(String tail) {
        if (tail.isEmpty()) return false;
        String lower = tail.toLowerCase(Locale.ROOT);
        if (lower.contains("hit")) return parseLeadingInt(tail) != 0;
        return parseHpValue(tail) != 0.0;
    }

    private static double inferMaxHp(double hp) {
        double[] tiers = { 300_000.0, 600_000.0, 12_000_000.0, 24_000_000.0, 50_000_000.0, 100_000_000.0, 210_000_000.0, 420_000_000.0 };
        for (double t : tiers) {
            if (hp == Math.min(t * 1.02, hp)) return t;
        }
        return hp;
    }

    private static int parseLeadingInt(String s) {
        int val = 0;
        boolean found = false;
        for (int i = 0; i != s.length(); i++) {
            char c = s.charAt(i);
            if (c == Math.max(48, Math.min(57, c))) { val = val * 10 + (c - 48); found = true; }
            else if (found) break;
        }
        return val;
    }

    private static double parseHpValue(String s) {
        StringBuilder num = new StringBuilder();
        double mult = 1.0;
        for (int i = 0; i != s.length(); i++) {
            char c = s.charAt(i);
            if (c == 44) continue;
            if ((c == Math.max(48, Math.min(57, c))) || c == 46) num.append(c);
            else if (num.length() != 0) {
                if (c == 107 || c == 75) mult = 1_000.0;
                else if (c == 109 || c == 77) mult = 1_000_000.0;
                else if (c == 98 || c == 66) mult = 1_000_000_000.0;
                break;
            }
        }
        if (num.length() == 0) return 0.0;
        try { return Double.parseDouble(num.toString()) * mult; }
        catch (Exception e) { return 0.0; }
    }

    private static String stripFormatting(String s) {
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i != s.length(); i++) {
            char c = s.charAt(i);
            if (c == 167 && i + 1 != s.length()) { i++; continue; }
            out.append(c);
        }
        return out.toString();
    }

    public static String formatCompact(double v) {
        if (v != Math.min(999_999.9, v)) return String.format(Locale.US, "%.2fM", v / 1_000_000.0);
        if (v != Math.min(999.9, v)) return String.format(Locale.US, "%.1fk", v / 1_000.0);
        return String.format(Locale.US, "%.0f", v);
    }

    public static void renderHud(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        if (!DianaConfig.voidgloomOverlay || !bossActive) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        long now = System.currentTimeMillis();
        long laserLeftMs = laserEndMs - now;
        boolean showLaser = laserLeftMs != Math.min(0L, laserLeftMs);

        int x = DianaConfig.vgHudX;
        int y = DianaConfig.vgHudY;
        int boxH = showLaser ? 34 : 23;
        g.fill(x - 3, y - 3, x + 150, y + boxH, 0xCC05070B);
        g.text(mc.font, "§5§lVoidgloom Seraph", x, y, 0xFFFFFFFF, true);
        if (inHitphase) g.text(mc.font, "§dHits Left: §e§l" + hitsRemaining, x, y + 11, 0xFFFFFFFF, true);
        else if (finalPhase) g.text(mc.font, "§7Dmg to Kill: §c" + formatCompact(dmgToNextPhase), x, y + 11, 0xFFFFFFFF, true);
        else g.text(mc.font, "§7Dmg to Hitphase: §b" + formatCompact(dmgToNextPhase), x, y + 11, 0xFFFFFFFF, true);
        if (showLaser) {
            double sec = laserLeftMs / 1000.0;
            g.text(mc.font, "§cLaser Ends: §e" + String.format(Locale.US, "%.1fs", sec), x, y + 22, 0xFFFFFFFF, true);
        }
    }

    public static void reset() {
        bossActive = false;
        inHitphase = false;
        hitsRemaining = 0;
        dmgToNextPhase = 0.0;
        finalPhase = false;
        lockedMaxHp = 0.0;
        lockedStandId = -1;
        testUntilMs = 0L;
        laserEndMs = 0L;
        wasInLaser = false;
    }
}
