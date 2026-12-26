package com.dianalite;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;

public class BurrowGuesser {
    private record SoundNode(Vec3 pos, float pitch, long time) {}

    private static final List<SoundNode> NODES = new ArrayList<>();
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
        if (Math.abs(volume - 1.0f) > 0.05f) return;

        long now = System.currentTimeMillis();
        if (now - lastSoundTime > 2500L) {
            NODES.clear();
        }
        lastSoundTime = now;

        Vec3 p = new Vec3(x, y, z);
        if (!NODES.isEmpty()) {
            SoundNode prev = NODES.get(NODES.size() - 1);
            if (p.distanceToSqr(prev.pos) < 0.04) return;
        }
        NODES.add(new SoundNode(p, pitch, now));
        if (NODES.size() > 12) {
            NODES.remove(0);
        }
        if (NODES.size() >= 3) {
            solveAndPublish();
        }
    }

    private static void solveAndPublish() {
        int n = NODES.size();
        SoundNode first = NODES.get(0);
        SoundNode prev = NODES.get(n - 2);
        SoundNode last = NODES.get(n - 1);

        Vec3 dir = last.pos.subtract(first.pos);
        Vec3 horiz = new Vec3(dir.x, 0.0, dir.z);
        double hLen = horiz.length();
        if (hLen < 0.5) return;
        Vec3 unit = horiz.scale(1.0 / hLen);

        double stepDist = last.pos.distanceTo(prev.pos);
        double dPitch = last.pitch - prev.pitch;
        double estDist;
        if (dPitch > 0.005 && stepDist > 0.1) {
            double remainingPitch = Math.max(0.0, 2.0 - last.pitch);
            estDist = (remainingPitch / dPitch) * stepDist;
            estDist = Math.max(6.0, Math.min(360.0, estDist));
        } else {
            estDist = Math.max(8.0, Math.min(350.0, Math.exp(2.05 * (2.0 - last.pitch)) * 4.5));
        }

        int gx = (int) Math.round(last.pos.x + unit.x * estDist);
        int gz = (int) Math.round(last.pos.z + unit.z * estDist);
        int gy = snapSurfaceY(gx, (int) Math.round(last.pos.y), gz);

        BlockPos next = new BlockPos(gx, gy, gz);
        if (currentGuess == null || next.distSqr(currentGuess) >= 4.0) {
            currentGuess = next;
            WaypointManager.setBurrowGuess(next);
        }
    }

    private static int snapSurfaceY(int x, int fallbackY, int z) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return fallbackY;
        for (int y = 145; y >= 55; y--) {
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
