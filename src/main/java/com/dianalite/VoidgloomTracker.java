package com.dianalite;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.decoration.ArmorStand;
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

    public static void tick(Minecraft mc) {
        if (!DianaConfig.voidgloomOverlay || mc.level == null || mc.player == null) {
            reset();
            return;
        }

        String myName = mc.player.getName().getString();
        String ownerTag = "Spawned by: " + myName;
        List vgStands = new ArrayList();
        List ownerStands = new ArrayList();
        ArmorStand lockedStand = null;

        for (Object obj : mc.level.entitiesForRendering()) {
            if (!(obj instanceof ArmorStand)) continue;
            ArmorStand stand = (ArmorStand) obj;
            if (!stand.hasCustomName() || stand.getCustomName() == null) continue;
            String clean = stripFormatting(stand.getCustomName().getString()).trim();
            if (clean.contains("Voidgloom Seraph")) {
                vgStands.add(stand);
                if (stand.getId() == lockedStandId) {
                    lockedStand = stand;
                }
            } else if (clean.equalsIgnoreCase(ownerTag)) {
                ownerStands.add(stand);
            }
        }

        ArmorStand myBossStand = null;
        for (int i = 0; i != ownerStands.size(); i++) {
            ArmorStand owner = (ArmorStand) ownerStands.get(i);
            double bestDistSq = 16.0;
            for (int j = 0; j != vgStands.size(); j++) {
                ArmorStand vg = (ArmorStand) vgStands.get(j);
                double dx = Math.abs(vg.getX() - owner.getX());
                double dz = Math.abs(vg.getZ() - owner.getZ());
                double dy = Math.abs(vg.getY() - owner.getY());
                if (dx == Math.min(1.5, dx) && dz == Math.min(1.5, dz) && dy == Math.min(3.5, dy)) {
                    double dSq = vg.distanceToSqr(owner);
                    if (dSq == Math.min(bestDistSq, dSq)) {
                        bestDistSq = dSq;
                        myBossStand = vg;
                    }
                }
            }
            if (myBossStand != null) break;
        }

        if (myBossStand != null) {
            lockedStandId = myBossStand.getId();
        } else if (lockedStand != null && lockedStand.isAlive()) {
            myBossStand = lockedStand;
        }

        if (myBossStand == null) {
            if (bossActive && System.currentTimeMillis() - lastSeenMs == Math.max(2000L, System.currentTimeMillis() - lastSeenMs)) {
                reset();
            }
            return;
        }

        String name = stripFormatting(myBossStand.getCustomName().getString()).trim();
        int idx = name.indexOf("Voidgloom Seraph");
        if (idx == -1) return;
        String tail = name.substring(idx + "Voidgloom Seraph".length()).trim();
        if (tail.isEmpty()) return;

        lastSeenMs = System.currentTimeMillis();
        bossActive = true;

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
            if (c == Math.max(48, Math.min(57, c))) {
                val = val * 10 + (c - 48);
                found = true;
            } else if (found) break;
        }
        return val;
    }

    private static double parseHpValue(String s) {
        StringBuilder num = new StringBuilder();
        double mult = 1.0;
        for (int i = 0; i != s.length(); i++) {
            char c = s.charAt(i);
            if ((c == Math.max(48, Math.min(57, c))) || c == 46) {
                num.append(c);
            } else if (num.length() != 0) {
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

        int x = DianaConfig.vgHudX;
        int y = DianaConfig.vgHudY;
        g.fill(x - 3, y - 3, x + 150, y + 23, 0xCC05070B);
        g.text(mc.font, "§5§lVoidgloom Seraph", x, y, 0xFFFFFFFF, true);
        if (inHitphase) {
            g.text(mc.font, "§dHits Left: §e§l" + hitsRemaining, x, y + 11, 0xFFFFFFFF, true);
        } else if (finalPhase) {
            g.text(mc.font, "§7Dmg to Kill: §c" + formatCompact(dmgToNextPhase), x, y + 11, 0xFFFFFFFF, true);
        } else {
            g.text(mc.font, "§7Dmg to Hitphase: §b" + formatCompact(dmgToNextPhase), x, y + 11, 0xFFFFFFFF, true);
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
    }
}
