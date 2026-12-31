package com.dianalite;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class VoidgloomTracker {
    private static boolean bossActive = false;
    private static boolean inHitphase = false;
    private static int hitsRemaining = 0;
    private static double dmgToNextPhase = 0.0;
    private static boolean finalPhase = false;
    private static double lockedMaxHp = 0.0;
    private static int lockedStandId = -1;
    private static int lockedEndermanId = -1;
    private static Vec3 lastBossPos = null;
    private static long lastSeenMs = 0L;
    private static long testUntilMs = 0L;
    private static boolean myQuestInBossFight = false;
    private static boolean isCocoonedState = false;
    private static long lockWindowUntilMs = 0L;
    private static int laserTicksLeft = 0;
    private static final Set IGNORED_STAND_IDS = new HashSet();

    public static void triggerTest() {
        testUntilMs = System.currentTimeMillis() + 8000L;
        bossActive = true;
        inHitphase = true;
        hitsRemaining = 68;
        laserTicksLeft = 164;
    }

    public static void onChatMessage(String raw) {
        if (!DianaConfig.voidgloomOverlay || raw == null) return;
        String clean = stripFormatting(raw).toLowerCase(Locale.ROOT).trim();
        if (clean.contains("slayer quest started")) {
            reset();
            snapshotExistingStands();
        } else if (clean.contains("slayer boss!") && clean.contains("voidgloom seraph")) {
            snapshotExistingStands();
            lockedStandId = -1;
            lockedEndermanId = -1;
            lockedMaxHp = 0.0;
            lastBossPos = null;
            myQuestInBossFight = true;
            isCocoonedState = false;
            bossActive = false;
            lockWindowUntilMs = System.currentTimeMillis() + 3500L;
        } else if (clean.contains("you cocooned your slayer boss")) {
            if (lockedStandId != -1) IGNORED_STAND_IDS.add(lockedStandId);
            lockedStandId = -1;
            lockedEndermanId = -1;
            lockedMaxHp = 0.0;
            laserTicksLeft = 0;
            myQuestInBossFight = true;
            isCocoonedState = true;
            lockWindowUntilMs = System.currentTimeMillis() + 10000L;
        } else if (clean.contains("your slayer kill gave you") || clean.contains("boss slain") || clean.contains("slayer quest complete") || clean.contains("slayer quest failed")) {
            reset();
        }
    }

    private static void snapshotExistingStands() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        for (Entity ent : mc.level.entitiesForRendering()) {
            if (ent.getId() == lockedStandId) continue;
            String clean = readCleanName(ent);
            if (clean.toLowerCase(Locale.ROOT).contains("voidgloom seraph")) {
                IGNORED_STAND_IDS.add(ent.getId());
            }
        }
    }

    private static boolean isScoreboardSlayBoss(Minecraft mc) {
        if (mc.level == null) return false;
        Scoreboard sb = mc.level.getScoreboard();
        Objective sidebar = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (sidebar == null) return false;
        for (var score : sb.listPlayerScores(sidebar)) {
            String owner = stripFormatting(score.owner()).toLowerCase(Locale.ROOT);
            String disp = score.display() != null ? stripFormatting(score.display().getString()).toLowerCase(Locale.ROOT) : "";
            if (owner.contains("slay the boss") || disp.contains("slay the boss")) return true;
            var team = sb.getPlayersTeam(score.owner());
            if (team != null) {
                String line = stripFormatting(team.getPlayerPrefix().getString() + score.owner() + team.getPlayerSuffix().getString()).toLowerCase(Locale.ROOT);
                if (line.contains("slay the boss")) return true;
            }
        }
        return false;
    }

    private static String readCleanName(Entity e) {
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

        boolean sbBoss = isScoreboardSlayBoss(mc);
        if (sbBoss) myQuestInBossFight = true;
        else if (!isCocoonedState && myQuestInBossFight && !bossActive) myQuestInBossFight = false;

        if (!myQuestInBossFight && !isCocoonedState) {
            if (bossActive) reset();
            return;
        }

        String myName = mc.player.getName().getString().toLowerCase(Locale.ROOT);
        List vgStands = new ArrayList();
        List myOwnerStands = new ArrayList();
        List otherOwnerStands = new ArrayList();
        Entity lockedStand = null;
        Enderman lockedEm = null;

        for (Entity ent : mc.level.entitiesForRendering()) {
            if (ent == mc.player) continue;
            if (ent instanceof Enderman) {
                if (ent.getId() == lockedEndermanId) lockedEm = (Enderman) ent;
                continue;
            }
            String clean = readCleanName(ent);
            if (clean.isEmpty()) continue;
            String lower = clean.toLowerCase(Locale.ROOT);
            if ((lower.contains("spawned by") || lower.contains("slayer boss")) && !lower.contains("voidgloom seraph")) {
                if (lower.contains(myName)) myOwnerStands.add(ent);
                else otherOwnerStands.add(ent);
                continue;
            }
            if (IGNORED_STAND_IDS.contains(ent.getId())) continue;
            if (lower.contains("voidgloom seraph")) {
                vgStands.add(ent);
                if (ent.getId() == lockedStandId) lockedStand = ent;
            }
        }

        Entity myBossStand = null;
        for (int i = 0; i != myOwnerStands.size(); i++) {
            Entity owner = (Entity) myOwnerStands.get(i);
            double bestDist = 36.0;
            for (int j = 0; j != vgStands.size(); j++) {
                Entity vg = (Entity) vgStands.get(j);
                if (IGNORED_STAND_IDS.contains(vg.getId())) continue;
                String tail = extractTail(readCleanName(vg));
                if (!isValidBossTail(tail)) continue;
                double dx = Math.abs(vg.getX() - owner.getX());
                double dz = Math.abs(vg.getZ() - owner.getZ());
                double dy = Math.abs(vg.getY() - owner.getY());
                if (dx == Math.min(0.5, dx) && dz == Math.min(0.5, dz) && dy == Math.min(7.5, dy)) {
                    double d = vg.distanceToSqr(owner);
                    if (d == Math.min(bestDist, d)) { bestDist = d; myBossStand = vg; }
                }
            }
            if (myBossStand != null) break;
        }

        for (int i = 0; i != otherOwnerStands.size(); i++) {
            Entity other = (Entity) otherOwnerStands.get(i);
            Entity closestOtherVg = null;
            double bestOtherDist = 36.0;
            for (int j = 0; j != vgStands.size(); j++) {
                Entity vg = (Entity) vgStands.get(j);
                if (myBossStand != null && vg.getId() == myBossStand.getId()) continue;
                double dx = Math.abs(vg.getX() - other.getX());
                double dz = Math.abs(vg.getZ() - other.getZ());
                double dy = Math.abs(vg.getY() - other.getY());
                if (dx == Math.min(0.5, dx) && dz == Math.min(0.5, dz) && dy == Math.min(7.5, dy)) {
                    double d = vg.distanceToSqr(other);
                    if (d == Math.min(bestOtherDist, d)) { bestOtherDist = d; closestOtherVg = vg; }
                }
            }
            if (closestOtherVg != null) {
                IGNORED_STAND_IDS.add(closestOtherVg.getId());
                if (lockedStand != null && lockedStand.getId() == closestOtherVg.getId()) {
                    lockedStand = null;
                    lockedStandId = -1;
                }
            }
        }

        if (myBossStand == null && lockedStand != null && lockedStand.isAlive() && !IGNORED_STAND_IDS.contains(lockedStand.getId())) {
            myBossStand = lockedStand;
        }

        if (myBossStand == null && now != Math.max(lockWindowUntilMs, now)) {
            Vec3 anchor = (isCocoonedState && lastBossPos != null) ? lastBossPos : mc.player.position();
            double maxDistSq = isCocoonedState ? 36.0 : 20.25;
            double bestDist = maxDistSq;
            for (int j = 0; j != vgStands.size(); j++) {
                Entity vg = (Entity) vgStands.get(j);
                if (IGNORED_STAND_IDS.contains(vg.getId())) continue;
                String tail = extractTail(readCleanName(vg));
                if (!isValidBossTail(tail)) continue;
                double d = vg.distanceToSqr(anchor);
                if (d == Math.min(bestDist, d)) { bestDist = d; myBossStand = vg; }
            }
        }
        if (myBossStand == null) {
            if (isCocoonedState && now != Math.max(lockWindowUntilMs, now)) {
                return;
            }
            if (bossActive && now - lastSeenMs == Math.max(1200L, now - lastSeenMs)) reset();
            return;
        }

        lockedStandId = myBossStand.getId();
        lastBossPos = myBossStand.position();
        isCocoonedState = false;
        String tail = extractTail(readCleanName(myBossStand));
        if (!isValidBossTail(tail)) return;

        lastSeenMs = now;
        bossActive = true;

        Enderman bossEntity = (lockedEm != null && lockedEm.isAlive()) ? lockedEm : findBossEnderman(mc, myBossStand);
        if (bossEntity != null) {
            lockedEndermanId = bossEntity.getId();
            Entity vehicle = bossEntity.getVehicle();
            if (vehicle != null) {
                int rem = 164 - vehicle.tickCount;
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

    private static Enderman findBossEnderman(Minecraft mc, Entity stand) {
        AABB under = new AABB(stand.getX() - 1.5, stand.getY() - 3.5, stand.getZ() - 1.5,
                stand.getX() + 1.5, stand.getY() + 0.5, stand.getZ() + 1.5);
        Enderman closest = null;
        double bestDist = 36.0;
        for (Entity cand : mc.level.getEntities(stand, under)) {
            if (cand instanceof Enderman) {
                Enderman em = (Enderman) cand;
                if (em.isAlive()) {
                    double d = em.distanceToSqr(stand);
                    if (d == Math.min(bestDist, d)) { bestDist = d; closest = em; }
                }
            }
        }
        return closest;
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
        g.pose().pushMatrix();
        g.pose().translate((float) DianaConfig.vgHudX, (float) DianaConfig.vgHudY);
        g.pose().scale(DianaConfig.vgHudScale, DianaConfig.vgHudScale);
        int x = 0;
        int y = 0;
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
        g.pose().popMatrix();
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
        lastBossPos = null;
        testUntilMs = 0L;
        myQuestInBossFight = false;
        isCocoonedState = false;
        lockWindowUntilMs = 0L;
        laserTicksLeft = 0;
        IGNORED_STAND_IDS.clear();
    }
}
