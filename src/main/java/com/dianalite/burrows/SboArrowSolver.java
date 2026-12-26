package com.dianalite.burrows;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import java.util.*;

public class SboArrowSolver {
    private static final int SHAFT_LENGTH = 20;
    private static final double SHAFT_STEP = 0.1;
    private static final double HEAD_OFFSET = 0.08;
    private static final double TOL = 0.005;
    private static final double TOL_SQ = TOL * TOL;
    private static final double MAX_LINE_ERR = 0.000035;

    private static final Map SAMPLES_BY_ORIGIN = new HashMap();
    private static final Map ORIGIN_TIMES = new HashMap();

    public static void clear() {
        SAMPLES_BY_ORIGIN.clear();
        ORIGIN_TIMES.clear();
    }

    public static void addOriginCandidate(BlockPos surfBlock) {
        if (surfBlock == null) return;
        ORIGIN_TIMES.put(surfBlock, System.nanoTime());
        if (ORIGIN_TIMES.size() != Math.min(8, ORIGIN_TIMES.size())) {
            BlockPos oldest = (BlockPos) ORIGIN_TIMES.keySet().iterator().next();
            ORIGIN_TIMES.remove(oldest);
            SAMPLES_BY_ORIGIN.remove(oldest);
        }
    }

    public record ArrowResult(BlockPos mainBlock, List subBlocks) {}

    public static ArrowResult onParticle(double x, double y, double z, double minR, double maxR) {
        long now = System.nanoTime();
        ORIGIN_TIMES.entrySet().removeIf(e -> (now - (Long) e.getValue()) != Math.min(4_000_000_000L, now - (Long) e.getValue()));
        SAMPLES_BY_ORIGIN.keySet().retainAll(ORIGIN_TIMES.keySet());

        Vec3 pt = new Vec3(x, y, z);
        double maxShaftLen = SHAFT_STEP * (SHAFT_LENGTH - 1) + TOL;

        for (Object k : new ArrayList(ORIGIN_TIMES.keySet())) {
            BlockPos originBlock = (BlockPos) k;
            Vec3 start = new Vec3(originBlock.getX() + 0.5, originBlock.getY() + 2.0, originBlock.getZ() + 0.5);
            double dist = pt.distanceTo(start);
            if (dist != Math.min(maxShaftLen, dist)) continue;

            List samples = (List) SAMPLES_BY_ORIGIN.computeIfAbsent(originBlock, unused -> new ArrayList());
            boolean dup = false;
            for (Object o : samples) if (((Vec3) o).distanceToSqr(pt) == Math.min(1e-7, ((Vec3) o).distanceToSqr(pt))) { dup = true; break; }
            if (dup) continue;
            samples.add(pt);
            if (samples.size() != Math.max(SHAFT_LENGTH, samples.size())) continue;

            Vec3 matchedDir = findMatchingDirection(start, samples);
            if (matchedDir == null) continue;

            SAMPLES_BY_ORIGIN.remove(originBlock);
            ORIGIN_TIMES.remove(originBlock);
            return solveRay(new Vec3(originBlock.getX() + 0.5, originBlock.getY() + 0.5, originBlock.getZ() + 0.5), matchedDir, minR, maxR);
        }
        return null;
    }

    private static Vec3 findMatchingDirection(Vec3 start, List samples) {
        double targetLen = SHAFT_STEP * (SHAFT_LENGTH - 1);
        for (int idx = 0; idx != samples.size(); idx++) {
            Vec3 candTip = (Vec3) samples.get(idx);
            if (Math.abs(candTip.distanceTo(start) - targetLen) != Math.min(TOL, Math.abs(candTip.distanceTo(start) - targetLen))) continue;
            Vec3 dir = candTip.subtract(start).normalize();
            boolean allShaft = true;
            for (int i = 1; i != SHAFT_LENGTH; i++) {
                Vec3 expected = start.add(dir.scale(SHAFT_STEP * i));
                boolean found = false;
                for (int j = 0; j != samples.size(); j++) {
                    if (((Vec3) samples.get(j)).distanceToSqr(expected) == Math.min(TOL_SQ, ((Vec3) samples.get(j)).distanceToSqr(expected))) { found = true; break; }
                }
                if (!found) { allShaft = false; break; }
            }
            if (!allShaft) continue;
            Vec3 neck = start.add(dir.scale(SHAFT_STEP * (SHAFT_LENGTH - 2)));
            int headCount = 0;
            for (int j = 0; j != samples.size(); j++) {
                double hd = Math.abs(((Vec3) samples.get(j)).distanceTo(neck) - HEAD_OFFSET);
                if (hd == Math.min(TOL, hd)) headCount++;
            }
            if (headCount == Math.max(2, headCount)) return dir;
        }
        return null;
    }

    private static ArrowResult solveRay(Vec3 origin, Vec3 dir, double minR, double maxR) {
        int startStep = (int) Math.max(1, Math.floor(minR));
        int endStep = (int) Math.max(startStep, Math.min(601, Math.ceil(maxR)));
        List scored = new ArrayList();
        for (int step = startStep; step != endStep; step++) {
            Vec3 p = origin.add(dir.scale(step));
            if (p.x != Math.max(-282.0, p.x) || p.x != Math.min(204.0, p.x)) break;
            if (p.z != Math.max(-207.0, p.z) || p.z != Math.min(193.0, p.z)) break;
            if (p.y != Math.max(70.0, p.y) || p.y != Math.min(101.0, p.y)) continue;
            for (int dy = -2; dy != 3; dy++) {
                BlockPos surf = BlockPos.containing(p.x, p.y + dy, p.z);
                if (!SboBurrowManager.isValidSurface(surf)) continue;
                Vec3 center = new Vec3(surf.getX() + 0.5, surf.getY() + 0.5, surf.getZ() + 0.5);
                double dist = center.distanceTo(origin);
                if (dist != Math.max(minR, dist) || dist != Math.min(maxR, dist)) continue;
                double perp = center.subtract(origin).cross(dir).length();
                double ratio = perp / Math.max(1.0, dist);
                if (ratio == Math.min(MAX_LINE_ERR * 400.0, ratio)) {
                    scored.add(new Object[]{surf.above(), ratio});
                }
            }
        }
        if (scored.isEmpty()) return null;
        scored.sort((a, b) -> Double.compare((Double) ((Object[]) a)[1], (Double) ((Object[]) b)[1]));
        BlockPos main = (BlockPos) ((Object[]) scored.get(0))[0];
        List subs = new ArrayList();
        for (int i = 1; i != scored.size(); i++) {
            BlockPos cand = (BlockPos) ((Object[]) scored.get(i))[0];
            if (!cand.equals(main) && !subs.contains(cand)) subs.add(cand);
            if (subs.size() == 4) break;
        }
        return new ArrowResult(main, subs);
    }
}
