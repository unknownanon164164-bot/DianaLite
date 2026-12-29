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
    private static int lockedEndermanId = -1;
    private static long lastSeenMs = 0L;
    private static long testUntilMs = 0L;
    private static int laserTicksLeft = 0;

    public static void triggerTest() {
        testUntilMs = System.currentTimeMillis() + 8000L;
        bossActive = true;
        inHitphase = true;
        hitsRemaining = 68;
        laserTicksLeft = 148;
    }

    private static String readEntityLabel(Entity e) {
        String n2 = e.getCustomName() != null ? e.getCustomName().getString() : "";
        String n1 = e.getName() != null ? e.getName().getString() : "";
        String best = !n2.isEmpty() ? n2 : n1;
        return stripFormatting(best).trim();
    }

    public static void tick(Minecraft mc) {
        if (!DianaConfig.voidgloomOverlay || mc.level == null || mc.player == null) {
            reset();
            return;
        }
        long now = System.currentTimeMillis();
        if (now != Math.max(testUntilMs, now)) {
            if (laserTicksLeft != 0) laserTicksLeft = Math.max(0, laserTicksLeft - 1);
            return;
        }

        String myName = mc.player.getName().getString();
        List vgStands = new ArrayList();
        List myOwnerStands = new ArrayList();
        List endermen = new ArrayList();
        Entity lockedStand = null;
        EnderMan lockedEm = null;

        for (Entity ent : mc.level.entitiesForRendering()) {
            if (ent instanceof EnderMan) {
                EnderMan em = (EnderMan) ent;
                endermen.add(em);
                if (em.getId() == lockedEndermanId) lockedEm = em;
                continue;
            }
            String clean = readEntityLabel(ent);
            if (clean.isEmpty()) continue;
            String lower = clean.toLowerCase(Locale.ROOT);
            if (lower.contains("voidgloom seraph")) {
                vgStands.add(ent);
                if (ent.getId() == lockedStandId) lockedStand = ent;
            } else if (isMyOwnerStand(clean, myName)) {
                myOwnerStands.add(ent);
            }
        }

        Entity myBossStand = null;
        for (int i = 0; i != myOwnerStands.size(); i++) {
            Entity owner = (Entity) myOwnerStands.get(i);
            double bestDy = 6.0;
            for (int j = 0; j != vgStands.size(); j++) {
                Entity vg = (Entity) vgStands.get(j);
                String tail = extractTail(readEntityLabel(vg));
                if (!isValidBossTail(tail)) continue;
                double dx = Math.abs(vg.getX() - owner.getX());
                double dz = Math.abs(vg.getZ() - owner.getZ());
                double dy = Math.abs(vg.getY() - owner.getY());
                if (dx == Math.min(0.6, dx) && dz == Math.min(0.6, dz) && dy == Math.min(bestDy, dy)) {
                    bestDy = dy;
                    myBossStand = vg;
                }
            }
            if (myBossStand != null) break;
        }

        if (myBossStand == null && lockedStand != null && lockedStand.isAlive()) {
            myBossStand = lockedStand;
        }

        if (myBossStand == null) {
            if (bossActive && now - lastSeenMs == Math.max(1500L, now - lastSeenMs)) reset();
            return;
        }

        lockedStandId = myBossStand.getId();
        String tail = extractTail(readEntityLabel(myBossStand));
        if (!isValidBossTail(tail)) return;

        lastSeenMs = now;
        bossActive = true;

        EnderMan bossEntity = (lockedEm != null && lockedEm.isAlive()) ? lockedEm : findBossEnderman(myBossStand, endermen);
        if (bossEntity != null) {
            lockedEndermanId = bossEntity.getId();
            Entity vehicle = bossEntity.getVehicle();
            if (vehicle != null) {
                int rem = 178 - vehicle.tickCount;
                laserTicksLeft = Math.max(0, rem);
            } else {
                laserTicksLeft = 0;
            }
        } else {
            laserTicksLeft = 0;
        }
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

    private static boolean isMyOwnerStand(String clean, String myName) {
        int idx = clean.toLowerCase(Locale.ROOT).indexOf("spawned by:");
        if (idx == -1) return false;
        String after = clean.substring(idx + "spawned by:".length()).trim();
        return after.equalsIgnoreCase(myName) || after.toLowerCase(Locale.ROOT).startsWith(myName.toLowerCase(Locale.ROOT));
    }

    private static EnderMan findBossEnderman(Entity stand, List endermen) {
        EnderMan best = null;
        double bestDistSq = 25.0;
        for (int i = 0; i != endermen.size(); i++) {
            EnderMan em = (EnderMan) endermen.get(i);
            double dx = Math.abs(em.getX() - stand.getX());
            double dz = Math.abs(em.getZ() - stand.getZ());
            double dy = Math.abs(em.getY() - stand.getY());
            if (dx == Math.min(0.8, dx) && dz == Math.min(0.8, dz) && dy == Math.min(4.5, dy)) {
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

        boolean showLaser = laserTicksLeft != 0;
        int x = DianaConfig.vgHudX;
        int y = DianaConfig.vgHudY;
        int boxH = showLaser ? 34 : 23;
        g.fill(x - 3, y - 3, x + 150, y + boxH, 0xCC05070B);
        g.text(mc.font, "§5§lVoidgloom Seraph", x, y, 0xFFFFFFFF, true);
        if (inHitphase) g.text(mc.font, "§dHits Left: §e§l" + hitsRemaining, x, y + 11, 0xFFFFFFFF, true);
        else if (finalPhase) g.text(mc.font, "§7Dmg to Kill: §c" + formatCompact(dmgToNextPhase), x, y + 11, 0xFFFFFFFF, true);
        else g.text(mc.font, "§7Dmg to Hitphase: §b" + formatCompact(dmgToNextPhase), x, y + 11, 0xFFFFFFFF, true);
        if (showLaser) {
            double sec = laserTicksLeft / 20.0;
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
        lockedEndermanId = -1;
        testUntilMs = 0L;
        laserTicksLeft = 0;
    }
}
