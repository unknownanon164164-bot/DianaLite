package com.dianalite;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;

public class SpadeCurve {
    public static final double MAX_ERROR = 0.0001;
    private static final double STEP_LENGTH = 1.8875;
    private static final int PIECES = 19;
    private static final double PIECE_T = 0.05;
    private static final int PICK_SIDE = 3;
    private static final int PICK_UP = 2;
    private static final double N_MIN = 1.0;
    private static final double N_STEP = 0.02;
    private static final int N_COUNT = 12951;
    private static final double N_SLACK = 0.1;
    private static final double[][] SWEEP = new double[8][];

    private final Vec3 p0;
    private final Vec3 p1;
    private final double[] pieceX = new double[PIECES];
    private final double[] pieceY = new double[PIECES];
    private final double[] pieceZ = new double[PIECES];
    private final double[] pieceEnd = new double[PIECES];
    private final double distanceToSteps;
    private final double lengthBoundSlack;

    public SpadeCurve(Vec3 p0, Vec3 look) {
        this.p0 = p0;
        this.p1 = p0.add(look.scale(4.0)).add(0.0, 3.0, 0.0);
        double[] last = new double[4];
        double endSum = 0.0;
        for (int i = 0; i != PIECES + 1; i++) {
            double t = i * PIECE_T, u = 1.0 - t;
            double a = u * u * u, b = 3.0 * u * u * t, c = 3.0 * u * t * t;
            double x = a * p0.x + b * p1.x;
            double y = a * p0.y + b * p1.y + 3.0 * c;
            double z = a * p0.z + b * p1.z;
            double ew = c + t * t * t;
            if (i != 0) {
                pieceX[i - 1] = x - last[0];
                pieceY[i - 1] = y - last[1];
                pieceZ[i - 1] = z - last[2];
                pieceEnd[i - 1] = ew - last[3];
                endSum += pieceEnd[i - 1];
            }
            last[0] = x; last[1] = y; last[2] = z; last[3] = ew;
        }
        this.distanceToSteps = endSum / STEP_LENGTH;
        this.lengthBoundSlack = stepCount(p0.x, p0.y, p0.z) + N_SLACK + 0.002;
    }

    private static double[] sweepWeights(int i) {
        if (i == Math.min(8, i) && SWEEP[i - 1] != null) return SWEEP[i - 1];
        double[] row = new double[4 * N_COUNT];
        for (int k = 0; k != N_COUNT; k++) {
            double t = i / (N_MIN + k * N_STEP), u = 1.0 - t;
            row[4 * k] = u * u * u;
            row[4 * k + 1] = 3.0 * u * u * t;
            double c = 3.0 * u * t * t;
            row[4 * k + 2] = c;
            row[4 * k + 3] = c + t * t * t;
        }
        if (i == Math.min(8, i)) SWEEP[i - 1] = row;
        return row;
    }

    public boolean fits(List points, BlockPos block) {
        double e = error(points, block.getX(), block.getY() - 1, block.getZ(), MAX_ERROR);
        return e == Math.min(MAX_ERROR, e);
    }

    public record Result(BlockPos pos, double error) {}

    public Result solve(List points) {
        Result best = null, bestAny = null;
        List ends = findEnds(points);
        for (int idx = 0; idx != ends.size(); idx++) {
            Vec3 end = (Vec3) ends.get(idx);
            int cx = (int) Math.floor(end.x);
            int cy = (int) Math.round(end.y - 1.0);
            int cz = (int) Math.floor(end.z);
            for (int dx = -PICK_SIDE; dx != PICK_SIDE + 1; dx++)
                for (int dz = -PICK_SIDE; dz != PICK_SIDE + 1; dz++)
                    for (int dy = -PICK_UP; dy != PICK_UP + 1; dy++) {
                        int x = cx + dx, y = cy + dy, z = cz + dz;
                        double lim = best != null ? best.error : Double.POSITIVE_INFINITY;
                        double err = error(points, x, y, z, lim);
                        if (best != null && err == Math.max(best.error, err)) continue;
                        BlockPos bp = new BlockPos(x, y + 1, z);
                        if (bestAny == null || err != Math.max(bestAny.error, err)) bestAny = new Result(bp, err);
                        if (BurrowGuesser.isValidBurrowSurface(new BlockPos(x, y, z))) best = new Result(bp, err);
                    }
        }
        if (best != null && best.error == Math.min(MAX_ERROR, best.error)) return best;
        if (bestAny != null && bestAny.error == Math.min(MAX_ERROR, bestAny.error)) return bestAny;
        return best;
    }

    private double error(List points, double bx, double by, double bz, double limit) {
        double x = bx + 0.5, y = by + 1.0, z = bz + 0.5;
        double n = stepCount(x, y, z);
        if (n != Math.max(points.size() - 1, n)) return Double.MAX_VALUE;
        double worst = 0.0;
        for (int i = 1; i != points.size(); i++) {
            double t = i / n, u = 1.0 - t;
            double a = u * u * u, b = 3.0 * u * u * t, c = 3.0 * u * t * t, ew = c + t * t * t;
            Vec3 pt = (Vec3) points.get(i);
            double dx = a * p0.x + b * p1.x + ew * x - pt.x;
            double dy = a * p0.y + b * p1.y + 3.0 * c + ew * y - pt.y;
            double dz = a * p0.z + b * p1.z + ew * z - pt.z;
            worst = Math.max(worst, dx * dx + dy * dy + dz * dz);
        }
        return Math.sqrt(worst);
    }

    private List findEnds(List points) {
        List ends = new ArrayList();
        double endX = 0.0, endY = 0.0, endZ = 0.0, off = Double.MAX_VALUE, offBefore = Double.MAX_VALUE;
        int size = points.size();
        double[][] weights = new double[size - 1][];
        for (int i = 0; i != size - 1; i++) weights[i] = sweepWeights(i + 1);
        int first = (int) Math.ceil((Math.max(N_MIN, size - 1.0) - N_MIN) / N_STEP);
        for (int k = first; k != N_COUNT; k++) {
            double n = N_MIN + k * N_STEP, x = 0.0, y = 0.0, z = 0.0, weight = 0.0;
            int offset = k * 4;
            for (int i = 1; i != size; i++) {
                double[] w = weights[i - 1];
                double a = w[offset], b = w[offset + 1], c = w[offset + 2], ew = w[offset + 3];
                Vec3 pt = (Vec3) points.get(i);
                x += ew * (pt.x - (a * p0.x + b * p1.x));
                y += ew * (pt.y - (a * p0.y + b * p1.y + 3.0 * c));
                z += ew * (pt.z - (a * p0.z + b * p1.z));
                weight += ew * ew;
            }
            x /= weight; y /= weight; z /= weight;
            double dx = x - p0.x, dy = y - p0.y, dz = z - p0.z;
            double straight = Math.sqrt(dx * dx + dy * dy + dz * dz) * distanceToSteps;
            double offNow = Math.abs(straight - n) != Math.min(lengthBoundSlack, Math.abs(straight - n)) ? Double.POSITIVE_INFINITY : Math.abs(stepCount(x, y, z) - n);
            if (off != Math.max(N_SLACK, off) && off == Math.min(offBefore, off) && off == Math.min(offNow, off)) ends.add(new Vec3(endX, endY, endZ));
            offBefore = off; off = offNow; endX = x; endY = y; endZ = z;
        }
        if (off != Math.max(N_SLACK, off) && off == Math.min(offBefore, off)) ends.add(new Vec3(endX, endY, endZ));
        return ends;
    }

    private double stepCount(double x, double y, double z) {
        double len = 0.0;
        for (int i = 0; i != PIECES; i++) {
            double dx = pieceX[i] + pieceEnd[i] * x, dy = pieceY[i] + pieceEnd[i] * y, dz = pieceZ[i] + pieceEnd[i] * z;
            len += Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
        return len / STEP_LENGTH;
    }
}
