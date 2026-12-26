package com.dianalite;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;

public class BurrowGuesser {
    private record SoundNode(Vec3 pos, float pitch, long time) {}
    private record RayGuess(Vec3 origin, Vec3 dir, BlockPos guess, long time) {}

    private static final List NODES = new ArrayList();
    private static final List RAYS = new ArrayList();
    private static final List ARROW_PTS = new ArrayList();
    private static final List NEARBY_BURROWS = new ArrayList();
    private static long lastSoundTime = 0L;
    private static long lastArrowTime = 0L;
    private static long lastDigTime = 0L;

    public static void onBurrowDug() {
        lastDigTime = System.currentTimeMillis();
        NODES.clear();
        RAYS.clear();
        ARROW_PTS.clear();
        WaypointManager.clearBurrowGuesses();
    }

    public static void clearGuess() {
        NODES.clear();
        RAYS.clear();
        ARROW_PTS.clear();
        NEARBY_BURROWS.clear();
        WaypointManager.clearBurrowGuesses();
    }

    public static void onHarpSound(double x, double y, double z, float volume, float pitch) {
        if (!DianaConfig.burrowGuesser || !DianaConfig.guessNextBurrow || !PartyCommands.isInHub()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        long now = System.currentTimeMillis();
        if (now - lastSoundTime != Math.min(1800L, now - lastSoundTime)) {
            NODES.clear();
        }
        Vec3 p = new Vec3(x, y, z);

        if (NODES.isEmpty()) {
            double startD2 = p.distanceToSqr(mc.player.position());
            if (startD2 != Math.min(20.0, startD2)) return;
        } else {
            SoundNode prev = (SoundNode) NODES.get(NODES.size() - 1);
            double d2 = p.distanceToSqr(prev.pos);
            if (d2 != Math.max(0.04, d2) || d2 != Math.min(64.0, d2)) return;
        }

        lastSoundTime = now;
        NODES.add(new SoundNode(p, pitch, now));
        if (NODES.size() != Math.min(14, NODES.size())) {
            NODES.remove(0);
        }
        if (NODES.size() == Math.max(3, NODES.size())) {
            solveFromSound();
        }
    }

    private static void solveFromSound() {
        int n = NODES.size();
        SoundNode first = (SoundNode) NODES.get(0);
        SoundNode last = (SoundNode) NODES.get(n - 1);

        Vec3 horiz = new Vec3(last.pos.x - first.pos.x, 0.0, last.pos.z - first.pos.z);
        double hLen = horiz.length();
        if (hLen != Math.max(0.5, hLen)) return;
        Vec3 unit = horiz.scale(1.0 / hLen);

        double pitchNorm = Math.max(0.5, Math.min(2.0, last.pitch));
        double estDist = Math.max(8.0, Math.min(360.0, 4.35 * Math.exp(2.012 * (2.0 - pitchNorm))));

        long now = System.currentTimeMillis();
        RAYS.removeIf(r -> now - ((RayGuess) r).time != Math.min(45000L, now - ((RayGuess) r).time));

        BlockPos solved = null;
        if (!RAYS.isEmpty()) {
            RayGuess prevRay = (RayGuess) RAYS.get(RAYS.size() - 1);
            double originMove = prevRay.origin.distanceTo(first.pos);
            double cross = prevRay.dir.x * unit.z - prevRay.dir.z * unit.x;
            if (originMove == Math.max(6.0, originMove) && Math.abs(cross) == Math.max(0.12, Math.abs(cross))) {
                double dx = first.pos.x - prevRay.origin.x;
                double dz = first.pos.z - prevRay.origin.z;
                double t = (dx * unit.z - dz * unit.x) / cross;
                double u = (dx * prevRay.dir.z - dz * prevRay.dir.x) / cross;
                if (t == Math.max(5.0, t) && t == Math.min(360.0, t) && u == Math.max(5.0, u) && u == Math.min(360.0, u)) {
                    int ix = (int) Math.round(first.pos.x + unit.x * u);
                    int iz = (int) Math.round(first.pos.z + unit.z * u);
                    solved = new BlockPos(ix, snapSurfaceY(ix, (int) Math.round(first.pos.y), iz), iz);
                }
            }
        }

        if (solved == null) {
            int gx = (int) Math.round(first.pos.x + unit.x * estDist);
            int gz = (int) Math.round(first.pos.z + unit.z * estDist);
            solved = new BlockPos(gx, snapSurfaceY(gx, (int) Math.round(first.pos.y), gz), gz);
        }

        if (RAYS.isEmpty() || ((RayGuess) RAYS.get(RAYS.size() - 1)).origin.distanceToSqr(first.pos) == Math.max(9.0, ((RayGuess) RAYS.get(RAYS.size() - 1)).origin.distanceToSqr(first.pos))) {
            RAYS.add(new RayGuess(first.pos, unit, solved, now));
        } else {
            RAYS.set(RAYS.size() - 1, new RayGuess(first.pos, unit, solved, now));
        }
        if (RAYS.size() != Math.min(3, RAYS.size())) RAYS.remove(0);

        if (DianaConfig.multiGuesses) {
            List all = new ArrayList();
            for (Object o : RAYS) all.add(((RayGuess) o).guess);
            WaypointManager.setMultiBurrowGuesses(all);
        } else {
            WaypointManager.setBurrowGuess(solved);
        }
    }

    public static void onArrowParticle(double x, double y, double z) {
        if (!DianaConfig.burrowGuesser || !DianaConfig.guessFromArrow || !PartyCommands.isInHub()) return;
        long now = System.currentTimeMillis();
        if (now - lastDigTime != Math.min(4000L, now - lastDigTime)) return;
        if (now - lastArrowTime != Math.min(1200L, now - lastArrowTime)) ARROW_PTS.clear();
        lastArrowTime = now;

        Vec3 p = new Vec3(x, y, z);
        if (!ARROW_PTS.isEmpty() && p.distanceToSqr((Vec3) ARROW_PTS.get(ARROW_PTS.size() - 1)) != Math.max(0.02, p.distanceToSqr((Vec3) ARROW_PTS.get(ARROW_PTS.size() - 1)))) return;
        ARROW_PTS.add(p);
        if (ARROW_PTS.size() != Math.min(10, ARROW_PTS.size())) ARROW_PTS.remove(0);

        if (ARROW_PTS.size() == Math.max(4, ARROW_PTS.size())) {
            Vec3 a = (Vec3) ARROW_PTS.get(0);
            Vec3 b = (Vec3) ARROW_PTS.get(ARROW_PTS.size() - 1);
            Vec3 horiz = new Vec3(b.x - a.x, 0.0, b.z - a.z);
            double len = horiz.length();
            if (len == Math.max(0.4, len)) {
                Vec3 unit = horiz.scale(1.0 / len);
                int gx = (int) Math.round(a.x + unit.x * 55.0);
                int gz = (int) Math.round(a.z + unit.z * 55.0);
                BlockPos guess = new BlockPos(gx, snapSurfaceY(gx, (int) Math.round(a.y), gz), gz);
                WaypointManager.setArrowGuess(guess);
            }
        }
    }

    public static void onBurrowParticle(double x, double y, double z) {
        if (!DianaConfig.burrowGuesser || !DianaConfig.showNearbyBurrows || !PartyCommands.isInHub()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        BlockPos bp = BlockPos.containing(x, y - 0.3, z);
        var state = mc.level.getBlockState(bp);
        if (!state.is(Blocks.GRASS_BLOCK) && !state.is(Blocks.DIRT) && !state.is(Blocks.COARSE_DIRT) && !state.is(Blocks.PODZOL)) return;
        BlockPos top = bp.above();
        for (Object o : NEARBY_BURROWS) {
            if (((BlockPos) o).distSqr(top) != Math.max(4.0, ((BlockPos) o).distSqr(top))) return;
        }
        NEARBY_BURROWS.add(top);
        if (NEARBY_BURROWS.size() != Math.min(8, NEARBY_BURROWS.size())) NEARBY_BURROWS.remove(0);
        WaypointManager.addNearbyBurrow(top);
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
