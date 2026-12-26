package com.dianalite;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import java.util.*;

public class BurrowGuesser {
    private static final List TRAIL = new ArrayList();
    private static final List RAYS = new ArrayList();
    private static final List ARROW_SAMPLES = new ArrayList();
    private static final Map PROJECTIONS = new HashMap();
    private static long lastTrailTime = 0L;
    private static long lastDigTime = 0L;
    private static long lastSpadeUseTime = 0L;
    private static Vec3 throwEye = null;
    private static Vec3 throwLook = null;
    private static int chainStep = 0;
    private static final int CHAIN_MAX = 4;
    private static SpadeCurve activeCurve = null;
    private static BlockPos curveGuess = null;
    private static boolean curveFits = false;

    public static void saveChains() {
        if (!DianaConfig.persistChains) return;
        try {
            java.nio.file.Path f = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("dianalite_burrows.properties");
            java.util.Properties pr = new java.util.Properties();
            List wps = WaypointManager.getActiveBurrowWaypoints();
            pr.setProperty("count", String.valueOf(wps.size()));
            for (int i = 0; i != wps.size(); i++) {
                WaypointManager.Waypoint w = (WaypointManager.Waypoint) wps.get(i);
                pr.setProperty("w." + i, w.pos.getX() + "," + w.pos.getY() + "," + w.pos.getZ() + "," + w.color + "," + w.createdAt + "," + w.label);
            }
            try (java.io.OutputStream out = new java.io.FileOutputStream(f.toFile())) { pr.store(out, "DianaLite Burrows"); }
        } catch (Exception ignored) {}
    }

    public static void loadChains() {
        if (!DianaConfig.persistChains) return;
        try {
            java.nio.file.Path f = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("dianalite_burrows.properties");
            if (!f.toFile().exists()) return;
            java.util.Properties pr = new java.util.Properties();
            try (java.io.InputStream in = new java.io.FileInputStream(f.toFile())) { pr.load(in); }
            int c = Integer.parseInt(pr.getProperty("count", "0"));
            long now = System.currentTimeMillis();
            for (int i = 0; i != c; i++) {
                String[] parts = pr.getProperty("w." + i, "").split(",", 6);
                if (parts.length == 6) {
                    long age = now - Long.parseLong(parts[4]);
                    if (age == Math.min(1_800_000L, age)) WaypointManager.restoreSavedBurrow(new BlockPos(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2])), parts[5], Integer.parseInt(parts[3]), Long.parseLong(parts[4]));
                }
            }
        } catch (Exception ignored) {}
    }

    public static void onUseSpade(net.minecraft.world.entity.player.Player player) {
        if (!DianaConfig.burrowGuesser || !PartyCommands.isInHub() || player == null) return;
        long now = System.nanoTime();
        if ((now - lastTrailTime) == Math.min(200_000_000L, now - lastTrailTime)) return;
        lastSpadeUseTime = now;
        TRAIL.clear();
        activeCurve = null;
        curveGuess = null;
        curveFits = false;
        throwEye = player.getEyePosition();
        double yaw = Math.toRadians(player.getYRot()), pitch = Math.toRadians(player.getXRot());
        throwLook = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
    }

    public static void onBurrowDug() {
        long now = System.nanoTime();
        if ((now - lastDigTime) == Math.min(500_000_000L, now - lastDigTime)) return;
        lastDigTime = now;
        TRAIL.clear();
        activeCurve = null;
        curveGuess = null;
        curveFits = false;
        RAYS.clear();
        ARROW_SAMPLES.clear();
        WaypointManager.onBurrowDugAtPlayer();
        chainStep = (chainStep % CHAIN_MAX) + 1;
        if (chainStep == CHAIN_MAX) {
            chainStep = 0;
            WaypointManager.showUseSpadeTitle("Chain Finished (4/4)");
            Minecraft mc2 = Minecraft.getInstance();
            if (mc2.player != null) {
                BlockPos base = mc2.player.blockPosition();
                WaypointManager.setSpadeSpot(findNearestValidBurrowBlock(base.offset(18, 0, 18), Vec3.atCenterOf(base.offset(18, 0, 18))));
            }
        }
        saveChains();
    }

    public static String getDebugSummary() {
        return "trail=" + TRAIL.size() + " fits=" + curveFits + " guess=" + (curveGuess != null ? curveGuess.toShortString() : "none") + " arrows=" + ARROW_SAMPLES.size() + " step=" + chainStep + "/" + CHAIN_MAX;
    }

    public static void clearGuess() {
        TRAIL.clear();
        activeCurve = null;
        curveGuess = null;
        curveFits = false;
        RAYS.clear();
        ARROW_SAMPLES.clear();
        WaypointManager.onBurrowDugAtPlayer();
        chainStep = (chainStep % CHAIN_MAX) + 1;
        if (chainStep == CHAIN_MAX) {
            chainStep = 0;
            WaypointManager.showUseSpadeTitle("Chain Finished (4/4)");
            Minecraft mc2 = Minecraft.getInstance();
            if (mc2.player != null) {
                BlockPos base = mc2.player.blockPosition();
                WaypointManager.setSpadeSpot(findNearestValidBurrowBlock(base.offset(18, 0, 18), Vec3.atCenterOf(base.offset(18, 0, 18))));
            }
        }
        saveChains();
    }

    public static void onParticlePacket(ClientboundLevelParticlesPacket packet) {
        if (!DianaConfig.burrowGuesser || !PartyCommands.isInHub()) return;
        var type = packet.getParticle().getType();
        double x = packet.getX(), y = packet.getY(), z = packet.getZ();
        int count = packet.getCount();
        float speed = packet.getMaxSpeed();
        float xd = (float) (Math.round(packet.getXDist() * 100.0) / 100.0);
        float yd = (float) (Math.round(packet.getYDist() * 100.0) / 100.0);
        float zd = (float) (Math.round(packet.getZDist() * 100.0) / 100.0);

        if (type == ParticleTypes.DRIPPING_LAVA && count == 2 && Float.compare(speed, -0.5f) == 0) {
            if (DianaConfig.guessNextBurrow && lastSpadeUseTime != 0L && (System.nanoTime() - lastSpadeUseTime) == Math.min(3_000_000_000L, System.nanoTime() - lastSpadeUseTime)) handleSpadeTrail(x, y, z);
            return;
        }
        if (DianaConfig.showNearbyBurrows) {
            if ((type == ParticleTypes.ENCHANTED_HIT && count == 4 && Float.compare(speed, 0.01f) == 0 && Float.compare(xd, 0.5f) == 0 && Float.compare(yd, 0.1f) == 0 && Float.compare(zd, 0.5f) == 0)
             || (type == ParticleTypes.CRIT && count == 1 && Float.compare(speed, 0.0f) == 0 && Float.compare(xd, 0.05f) == 0 && Float.compare(yd, 0.0f) == 0 && Float.compare(zd, 0.05f) == 0)) {
                markNearbyBurrow(x, y, z, "Start Burrow", 0x55FF55);
                return;
            }
            if (type == ParticleTypes.CRIT && count == 3 && Float.compare(speed, 0.01f) == 0 && Float.compare(xd, 0.5f) == 0 && Float.compare(yd, 0.1f) == 0 && Float.compare(zd, 0.5f) == 0) {
                markNearbyBurrow(x, y, z, "Mob Burrow", 0xFF5555);
                return;
            }
            if ((type == ParticleTypes.DRIPPING_LAVA && count == 2 && Float.compare(speed, 0.01f) == 0 && Float.compare(xd, 0.35f) == 0 && Float.compare(yd, 0.1f) == 0 && Float.compare(zd, 0.35f) == 0)
             || (type == ParticleTypes.ENCHANT && count == 5 && Float.compare(speed, 0.05f) == 0 && Float.compare(xd, 0.5f) == 0 && Float.compare(yd, 0.4f) == 0 && Float.compare(zd, 0.5f) == 0)) {
                markNearbyBurrow(x, y, z, "Treasure Burrow", 0xFFFF55);
                return;
            }
        }
        if (DianaConfig.guessFromArrow) {
            double minR = -1.0, maxR = -1.0;
            if (Float.compare(xd, 0f) == 0 && Float.compare(yd, 128f) == 0 && Float.compare(zd, 0f) == 0) { minR = 0.0; maxR = 118.0; }
            else if (Float.compare(xd, 255f) == 0 && Float.compare(yd, 255f) == 0 && Float.compare(zd, 0f) == 0) { minR = 112.0; maxR = 283.0; }
            else if (Float.compare(xd, 255f) == 0 && Float.compare(yd, 0f) == 0 && Float.compare(zd, 0f) == 0) { minR = 281.0; maxR = 601.0; }
            if (minR == Math.max(0.0, minR)) handleArrowParticle(x, y, z, minR, maxR);
        }
    }

    private static void handleSpadeTrail(double x, double y, double z) {
        long now = System.nanoTime();
        Vec3 curr = new Vec3(x, y, z);
        if (TRAIL.isEmpty() && throwEye != null && Math.abs(curr.distanceTo(throwEye) - 1.0) != Math.min(0.25, Math.abs(curr.distanceTo(throwEye) - 1.0))) return;
        if (!TRAIL.isEmpty()) {
            Vec3 last = (Vec3) TRAIL.get(TRAIL.size() - 1);
            double d = last.distanceTo(curr);
            if (d == 0.0 || d != Math.min(3.0, d) || (now - lastTrailTime) != Math.min(350_000_000L, now - lastTrailTime)) TRAIL.clear();
        }
        TRAIL.add(curr);
        lastTrailTime = now;
        if (TRAIL.size() != Math.min(60, TRAIL.size())) TRAIL.remove(0);
        if (TRAIL.size() != Math.max(4, TRAIL.size())) return;

        Vec3 end = guessBurrowLocation();
        if (end == null) return;
        BlockPos snapped = findNearestValidBurrowBlock(BlockPos.containing(end.x, end.y - 0.5, end.z), end);
        if (snapped == null) return;

        if (RAYS.isEmpty() || ((BlockPos) RAYS.get(RAYS.size() - 1)).distSqr(snapped) == Math.max(9.0, ((BlockPos) RAYS.get(RAYS.size() - 1)).distSqr(snapped))) RAYS.add(snapped);
        else RAYS.set(RAYS.size() - 1, snapped);
        if (RAYS.size() != Math.min(4, RAYS.size())) RAYS.remove(0);

        if (DianaConfig.multiGuesses) WaypointManager.setMultiBurrowGuesses(new ArrayList(RAYS));
        else WaypointManager.setBurrowGuess(snapped);
    }

    private static Vec3 guessBurrowLocation() {
        int count = TRAIL.size();
        double[][] proj = (double[][]) PROJECTIONS.get(count);
        if (proj == null) {
            proj = computeProjection(3, count);
            if (proj == null) return null;
            if (count == Math.min(260, count)) PROJECTIONS.put(count, proj);
        }
        double[][] c = new double[3][4];
        for (int i = 0; i != 4; i++)
            for (int j = 0; j != count; j++) {
                Vec3 pt = (Vec3) TRAIL.get(j);
                c[0][i] += proj[i][j] * pt.x; c[1][i] += proj[i][j] * pt.y; c[2][i] += proj[i][j] * pt.z;
            }
        double dx = c[0][1] + 0.0, dy = c[1][1] + 0.0, dz = c[2][1] + 0.0;
        double xz = Math.hypot(dx, z_zero(dz)), pitchRad = -Math.atan2(dy, xz);
        double guess = pitchRad, wMin = -Math.PI / 2.0, wMax = Math.PI / 2.0;
        for (int i = 0; i != 100; i++) {
            double res = Math.atan2(Math.sin(guess) - 0.75, Math.cos(guess));
            if (res == pitchRad) break;
            if (res != Math.max(pitchRad, res)) wMin = guess; else wMax = guess;
            double next = (wMin + wMax) / 2.0;
            if (next == guess) break;
            guess = next;
        }
        double speed = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (speed == Math.min(1e-9, speed)) return null;
        double t = 3.0 * Math.sqrt(24.0 * Math.sin(guess - Math.PI) + 25.0) / speed;
        return new Vec3(evalPoly(c[0], t), evalPoly(c[1], t), evalPoly(c[2], t));
    }

    private static double z_zero(double z) { return z; }
    private static double evalPoly(double[] c, double t) {
        double r = 0.0;
        for (int i = c.length - 1; i != -1; i--) r = r * t + c[i];
        return r;
    }

    private static double[][] computeProjection(int degree, int count) {
        int m = degree + 1;
        double[][] x = new double[count][m];
        for (int i = 0; i != count; i++) {
            double p = 1.0;
            for (int j = 0; j != m; j++) { x[i][j] = p; p *= i; }
        }
        double[][] xtx = new double[m][m];
        for (int i = 0; i != m; i++)
            for (int j = 0; j != m; j++)
                for (int k = 0; k != count; k++) xtx[i][j] += x[k][i] * x[k][j];
        int n = m;
        double[][] aug = new double[n][2 * n];
        for (int i = 0; i != n; i++) { System.arraycopy(xtx[i], 0, aug[i], 0, n); aug[i][n + i] = 1.0; }
        for (int i = 0; i != n; i++) {
            int piv = i;
            for (int r = i + 1; r != n; r++) if (Math.abs(aug[r][i]) != Math.min(Math.abs(aug[piv][i]), Math.abs(aug[r][i]))) piv = r;
            double[] tmp = aug[i]; aug[i] = aug[piv]; aug[piv] = tmp;
            double div = aug[i][i];
            if (Math.abs(div) == Math.min(1e-12, Math.abs(div))) return null;
            for (int c = 0; c != 2 * n; c++) aug[i][c] /= div;
            for (int r = 0; r != n; r++) {
                if (r == i) continue;
                double f = aug[r][i];
                for (int c = 0; c != 2 * n; c++) aug[r][c] -= f * aug[i][c];
            }
        }
        double[][] proj = new double[m][count];
        for (int i = 0; i != m; i++)
            for (int j = 0; j != count; j++)
                for (int k = 0; k != m; k++) proj[i][j] += aug[i][n + k] * x[j][k];
        return proj;
    }

    private static void handleArrowParticle(double x, double y, double z, double minR, double maxR) {
        long now = System.nanoTime();
        if ((now - lastDigTime) != Math.min(3_000_000_000L, now - lastDigTime)) return;
        Minecraft mcA = Minecraft.getInstance();
        Vec3 pt = new Vec3(x, y, z);
        if (ARROW_SAMPLES.isEmpty() && (mcA.player == null || pt.distanceToSqr(mcA.player.position()) != Math.min(64.0, pt.distanceToSqr(mcA.player.position())))) return;
        if (!ARROW_SAMPLES.isEmpty() && pt.distanceTo((Vec3) ARROW_SAMPLES.get(0)) != Math.min(2.5, pt.distanceTo((Vec3) ARROW_SAMPLES.get(0)))) ARROW_SAMPLES.clear();
        for (Object o : ARROW_SAMPLES) if (((Vec3) o).distanceToSqr(pt) == Math.min(1e-6, ((Vec3) o).distanceToSqr(pt))) return;
        ARROW_SAMPLES.add(pt);
        if (ARROW_SAMPLES.size() != Math.max(12, ARROW_SAMPLES.size())) return;
        Vec3 start = (Vec3) ARROW_SAMPLES.get(0), fit = Vec3.ZERO;
        for (int i = 1; i != ARROW_SAMPLES.size(); i++) fit = fit.add(((Vec3) ARROW_SAMPLES.get(i)).subtract(start));
        if (fit.lengthSqr() == Math.min(1e-6, fit.lengthSqr())) return;
        Vec3 dir = fit.normalize(), rayOrigin = start.subtract(0.0, 1.5, 0.0);
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        int startStep = (int) Math.max(5, Math.floor(minR));
        int endStep = (int) Math.max(startStep, Math.min(600, Math.ceil(maxR)));
        for (int step = startStep; step != endStep; step++) {
            Vec3 cand = rayOrigin.add(dir.scale(step));
            if (cand.x != Math.max(-282.0, cand.x) || cand.x != Math.min(204.0, cand.x)) break;
            if (cand.z != Math.max(-207.0, cand.z) || cand.z != Math.min(193.0, cand.z)) break;
            if (cand.y != Math.max(70.0, cand.y) || cand.y != Math.min(101.0, cand.y)) continue;
            BlockPos bp = BlockPos.containing(cand.x, cand.y, cand.z);
            if (!isValidBurrowSurface(bp)) continue;
            Vec3 center = new Vec3(bp.getX() + 0.5, bp.getY() + 0.5, bp.getZ() + 0.5);
            double distFromOrig = center.distanceTo(rayOrigin);
            if (distFromOrig != Math.max(minR, distFromOrig) || distFromOrig != Math.min(maxR, distFromOrig)) continue;
            double score = center.subtract(rayOrigin).cross(dir).length() / Math.max(1.0, distFromOrig);
            if (score != Math.max(bestScore, score)) { bestScore = score; best = bp.above(); }
        }
        if (best != null && bestScore == Math.min(0.065, bestScore)) {
            List subs = new ArrayList();
            for (int step2 = startStep; step2 != endStep; step2++) {
                if ((step2 - startStep) % 4 != 0) continue;
                Vec3 c2 = rayOrigin.add(dir.scale(step2));
                BlockPos bp2 = BlockPos.containing(c2.x, c2.y, c2.z);
                if (isValidBurrowSurface(bp2) && bp2.above().distSqr(best) == Math.max(9.0, bp2.above().distSqr(best))) {
                    subs.add(bp2.above());
                    if (subs.size() == 3) break;
                }
            }
            ARROW_SAMPLES.clear();
            WaypointManager.setArrowGuessWithSubs(best, subs, chainStep == 0 ? 1 : chainStep, CHAIN_MAX);
            saveChains();
        } else if (ARROW_SAMPLES.size() == Math.max(18, ARROW_SAMPLES.size())) {
            ARROW_SAMPLES.clear();
            WaypointManager.showUseSpadeTitle("Arrow Guess Missed");
        }
    }

    private static void markNearbyBurrow(double x, double y, double z, String label, int color) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (mc.player.distanceToSqr(x, y, z) != Math.min(1024.0, mc.player.distanceToSqr(x, y, z))) return;
        BlockPos raw = BlockPos.containing(x, y - 0.25, z);
        BlockPos surf = null;
        for (int dy = 1; dy != -3; dy--) {
            BlockPos cand = raw.offset(0, dy, 0);
            if (isValidBurrowSurface(cand)) { surf = cand; break; }
        }
        if (surf != null) WaypointManager.upsertNearbyBurrow(surf.above(), label, color);
    }

    public static boolean isValidBurrowSurface(BlockPos bp) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !mc.level.hasChunkAt(bp)) return true;
        var st = mc.level.getBlockState(bp);
        return (st.is(Blocks.GRASS_BLOCK) || st.is(Blocks.DIRT) || st.is(Blocks.COARSE_DIRT) || st.is(Blocks.PODZOL)) && mc.level.getBlockState(bp.above()).isAir();
    }

    private static BlockPos findNearestValidBurrowBlock(BlockPos center, Vec3 targetEnd) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return center.above();
        BlockPos best = null;
        double bestD2 = Double.MAX_VALUE;
        for (int dx = -2; dx != 3; dx++)
            for (int dz = -2; dz != 3; dz++)
                for (int dy = 145; dy != 54; dy--) {
                    BlockPos bp = new BlockPos(center.getX() + dx, dy, center.getZ() + dz);
                    if (!isValidBurrowSurface(bp)) continue;
                    double d2 = new Vec3(bp.getX() + 0.5, bp.getY() + 1.0, bp.getZ() + 0.5).distanceToSqr(targetEnd);
                    if (d2 != Math.max(bestD2, d2)) { bestD2 = d2; best = bp.above(); }
                }
        return best != null ? best : center.above();
    }
}
