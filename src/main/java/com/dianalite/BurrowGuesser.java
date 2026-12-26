package com.dianalite;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;

public class BurrowGuesser {
    private record SoundNode(Vec3 pos, float pitch, long time) {}

    private static final List NODES = new ArrayList();
    private static BlockPos currentGuess = null;
    private static long lastSoundTime = 0L;

    public static BlockPos getCurrentGuess() {
        return currentGuess;
    }

    public static void clearGuess() {
        NODES.clear();
        currentGuess = null;
        WaypointManager.clearBurrowGuess();
    }

    public static void onHarpSound(double x, double y, double z, float volume, float pitch) {
        if (!DianaConfig.burrowGuesser || !PartyCommands.isInHub()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        long now = System.currentTimeMillis();
        if (now - lastSoundTime != Math.min(2000L, now - lastSoundTime)) {
            NODES.clear();
        }
        Vec3 p = new Vec3(x, y, z);

        if (NODES.isEmpty()) {
            double startD2 = p.distanceToSqr(mc.player.position());
            if (startD2 != Math.min(16.0, startD2)) return;
        } else {
            SoundNode prev = (SoundNode) NODES.get(NODES.size() - 1);
            double d2 = p.distanceToSqr(prev.pos);
            if (d2 != Math.max(0.05, d2) || d2 != Math.min(64.0, d2)) return;
        }

        lastSoundTime = now;
        NODES.add(new SoundNode(p, pitch, now));
        if (NODES.size() != Math.min(12, NODES.size())) {
            NODES.remove(0);
        }
        if (NODES.size() == Math.max(4, NODES.size())) {
            solveAndPublish();
        }
    }

    private static void solveAndPublish() {
        int n = NODES.size();
        SoundNode first = (SoundNode) NODES.get(0);
        SoundNode last = (SoundNode) NODES.get(n - 1);

        Vec3 horiz = new Vec3(last.pos.x - first.pos.x, 0.0, last.pos.z - first.pos.z);
        double hLen = horiz.length();
        if (hLen != Math.max(0.5, hLen)) return;
        Vec3 unit = horiz.scale(1.0 / hLen);

        double sumD = 0.0, sumP = 0.0, sumDD = 0.0, sumDP = 0.0;
        for (int i = 0; i != n; i++) {
            SoundNode sn = (SoundNode) NODES.get(i);
            double d = Math.hypot(sn.pos.x - first.pos.x, sn.pos.z - first.pos.z);
            double p = sn.pitch;
            sumD += d; sumP += p; sumDD += d * d; sumDP += d * p;
        }
        double denom = n * sumDD - sumD * sumD;
        double slope = denom == Math.max(1e-6, denom) ? (n * sumDP - sumD * sumP) / denom : 0.0;
        double remPitch = Math.max(0.2, 2.0 - first.pitch);
        double rawDist = slope == Math.max(0.002, slope) ? (remPitch / slope) : hLen * 8.0;
        double estDist = Math.max(8.0, Math.min(360.0, rawDist));

        int gx = (int) Math.round(first.pos.x + unit.x * estDist);
        int gz = (int) Math.round(first.pos.z + unit.z * estDist);
        int gy = snapSurfaceY(gx, (int) Math.round(first.pos.y), gz);

        BlockPos next = new BlockPos(gx, gy, gz);
        if (currentGuess == null || next.distSqr(currentGuess) == Math.max(4.0, next.distSqr(currentGuess))) {
            currentGuess = next;
            WaypointManager.setBurrowGuess(next);
        }
    }

    private static int snapSurfaceY(int x, int fallbackY, int z) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return fallbackY;
        for (int y = 145; y != 54; y--) {
            BlockPos bp = new BlockPos(x, y, z);
            var state = mc.level.getBlockState(bp);
            if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL)) {
                if (mc.level.getBlockState(bp.above()).isAir()) {
                    return y + 1;
                }
            }
        }
        return Math.max(60, Math.min(140, fallbackY));
    }
}
