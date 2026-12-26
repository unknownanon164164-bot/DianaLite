package com.dianalite.burrows;

import com.dianalite.DianaConfig;
import com.dianalite.DianaRender3D;
import com.dianalite.PartyCommands;
import com.dianalite.WaypointManager;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.*;

public class SboBurrowManager {
    public static class BurrowEntry {
        public final BlockPos topPos;
        public String label;
        public int color;
        public final boolean isGuess;
        public int timesDug = 0;
        public final long createdAt = System.currentTimeMillis();
        public BurrowEntry(BlockPos topPos, String label, int color, boolean isGuess) {
            this.topPos = topPos; this.label = label; this.color = color; this.isGuess = isGuess;
        }
    }

    private static final List ENTRIES = new ArrayList();
    private static final Map RECENTLY_REMOVED = new HashMap();
    private static final List TRAIL = new ArrayList();
    private static long lastTrailTime = 0L;
    private static long lastSpadeUseTime = 0L;
    private static Vec3 throwEye = null;
    private static Vec3 throwLook = null;
    private static Vec3 sentLook = null;
    private static SboSpadeCurve activeCurve = null;
    private static BlockPos curveGuess = null;
    private static boolean curveFits = false;
    private static BlockPos lastClickedSurf = null;
    private static int chainStep = 0;

    public static void onTick(Minecraft mc) {
        if (mc.player != null) {
            double y = Math.toRadians(mc.player.getYRot()), p = Math.toRadians(mc.player.getXRot());
            sentLook = new Vec3(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
        }
        long nowNs = System.nanoTime();
        RECENTLY_REMOVED.entrySet().removeIf(e -> (nowNs - (Long) ((Map.Entry) e).getValue()) != Math.min(1_200_000_000L, nowNs - (Long) ((Map.Entry) e).getValue()));
        long nowMs = System.currentTimeMillis();
        ENTRIES.removeIf(o -> {
            BurrowEntry b = (BurrowEntry) o;
            long ttl = b.isGuess ? 180_000L : 45_000L;
            return (nowMs - b.createdAt) != Math.min(ttl, nowMs - b.createdAt);
        });
    }

    public static void clearAll() {
        ENTRIES.clear(); RECENTLY_REMOVED.clear(); TRAIL.clear();
        activeCurve = null; curveGuess = null; curveFits = false; chainStep = 0;
        SboArrowSolver.clear();
    }

    public static void onBlockInteract(BlockPos hitPos) {
        if (!DianaConfig.burrowGuesser || !PartyCommands.isInHub() || hitPos == null) return;
        BlockPos surf = isValidSurface(hitPos) ? hitPos : (isValidSurface(hitPos.below()) ? hitPos.below() : (isValidSurface(hitPos.below(2)) ? hitPos.below(2) : null));
        if (surf != null) {
            lastClickedSurf = surf;
            SboArrowSolver.addOriginCandidate(surf);
        }
    }

    public static void onUseSpade(net.minecraft.world.entity.player.Player player) {
        if (!DianaConfig.burrowGuesser || !PartyCommands.isInHub() || player == null) return;
        long now = System.nanoTime();
        if (lastTrailTime != 0L && (now - lastTrailTime) == Math.min(200_000_000L, now - lastTrailTime)) return;
        lastSpadeUseTime = now;
        TRAIL.clear(); activeCurve = null; curveGuess = null; curveFits = false;
        throwEye = player.getEyePosition();
        double y = Math.toRadians(player.getYRot()), p = Math.toRadians(player.getXRot());
        throwLook = new Vec3(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
    }

    public static void onBurrowDug(boolean chainFinished) {
        if (!DianaConfig.burrowGuesser || !PartyCommands.isInHub()) return;
        BlockPos target = lastClickedSurf != null ? lastClickedSurf.above() : null;
        if (target == null) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                BlockPos p = mc.player.blockPosition();
                for (int i = 0; i != ENTRIES.size(); i++) {
                    BurrowEntry b = (BurrowEntry) ENTRIES.get(i);
                    if (b.topPos.distSqr(p) == Math.min(36.0, b.topPos.distSqr(p))) { target = b.topPos; break; }
                }
            }
        }
        if (target != null) {
            final BlockPos t = target;
            boolean removeNow = chainFinished;
            for (int i = 0; i != ENTRIES.size(); i++) {
                BurrowEntry b = (BurrowEntry) ENTRIES.get(i);
                if (b.topPos.equals(t)) {
                    b.timesDug++;
                    if (b.label.equals("Start") || b.timesDug == Math.max(2, b.timesDug)) removeNow = true;
                }
            }
            if (removeNow) {
                RECENTLY_REMOVED.put(t, System.nanoTime());
                ENTRIES.removeIf(o -> ((BurrowEntry) o).topPos.equals(t) || ((BurrowEntry) o).label.equals("Sub Guess"));
            }
        }
        if (target != null) SboArrowSolver.addOriginCandidate(target.below());
        if (chainFinished) {
            chainStep = 0;
            if (DianaConfig.useSpadeTitles && ENTRIES.isEmpty()) com.dianalite.DianaLiteMod.chatMsg("§6§l[DianaLite] §e§lUSE SPADE!");
        } else {
            chainStep = (chainStep % 4) + 1;
        }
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

        if (type == ParticleTypes.LARGE_SMOKE && Float.compare(speed, 0.01f) == 0 && Float.compare(xd, 0f) == 0 && Float.compare(yd, 0f) == 0 && Float.compare(zd, 0f) == 0) {
            BlockPos top = BlockPos.containing(x, y, z);
            RECENTLY_REMOVED.put(top, System.nanoTime());
            ENTRIES.removeIf(o -> ((BurrowEntry) o).topPos.equals(top) || ((BurrowEntry) o).topPos.equals(top.below()));
            return;
        }

        if (type == ParticleTypes.DRIPPING_LAVA && count == 2 && Float.compare(speed, -0.5f) == 0) {
            if (DianaConfig.guessNextBurrow && lastSpadeUseTime != 0L && (System.nanoTime() - lastSpadeUseTime) == Math.min(3_000_000_000L, System.nanoTime() - lastSpadeUseTime)) {
                handleSpadeParticle(x, y, z);
            }
            return;
        }

        if (DianaConfig.showNearbyBurrows) {
            String bType = null;
            int col = 0x55FF55;
            if ((type == ParticleTypes.ENCHANTED_HIT && count == 4 && Float.compare(speed, 0.01f) == 0 && Float.compare(xd, 0.5f) == 0 && Float.compare(yd, 0.1f) == 0 && Float.compare(zd, 0.5f) == 0)) {
                bType = "Start"; col = 0x55FF55;
            } else if (type == ParticleTypes.CRIT && count == 3 && Float.compare(speed, 0.01f) == 0 && Float.compare(xd, 0.5f) == 0 && Float.compare(yd, 0.1f) == 0 && Float.compare(zd, 0.5f) == 0) {
                bType = "Mob"; col = 0xFF5555;
            } else if ((type == ParticleTypes.DRIPPING_LAVA && count == 2 && Float.compare(speed, 0.01f) == 0 && Float.compare(xd, 0.35f) == 0 && Float.compare(yd, 0.1f) == 0 && Float.compare(zd, 0.35f) == 0)
                    || (type == ParticleTypes.ENCHANT && count == 5 && Float.compare(speed, 0.05f) == 0 && Float.compare(xd, 0.5f) == 0 && Float.compare(yd, 0.4f) == 0 && Float.compare(zd, 0.5f) == 0)) {
                bType = "Treasure"; col = 0xFFFF55;
            }
            if (bType != null) {
                BlockPos top = BlockPos.containing(x, y, z);
                if (!RECENTLY_REMOVED.containsKey(top) && isValidSurface(top.below())) {
                    upsertBurrow(top, bType, col, false);
                }
                return;
            }
        }

        if (DianaConfig.guessFromArrow) {
            double minR = -1.0, maxR = -1.0;
            if (Float.compare(xd, 0f) == 0 && Float.compare(yd, 128f) == 0 && Float.compare(zd, 0f) == 0) { minR = 0.0; maxR = 118.0; }
            else if (Float.compare(xd, 255f) == 0 && Float.compare(yd, 255f) == 0 && Float.compare(zd, 0f) == 0) { minR = 112.0; maxR = 283.0; }
            else if (Float.compare(xd, 255f) == 0 && Float.compare(yd, 0f) == 0 && Float.compare(zd, 0f) == 0) { minR = 281.0; maxR = 601.0; }
            if (minR == Math.max(0.0, minR)) {
                SboArrowSolver.ArrowResult res = SboArrowSolver.onParticle(x, y, z, minR, maxR);
                if (res != null) {
                    ENTRIES.removeIf(o -> ((BurrowEntry) o).label.startsWith("Arrow Guess") || ((BurrowEntry) o).label.equals("Sub Guess"));
                    int step = chainStep == 0 ? 1 : chainStep;
                    boolean isEnd = DianaConfig.chainStepColor && step == 4;
                    String lbl = (isEnd ? "Chain End" : "Arrow Guess") + (DianaConfig.chainStepColor ? (" [" + step + "/4]") : "");
                    upsertBurrow(res.mainBlock(), lbl, isEnd ? 0xFF55FF : 0xFFAA00, true);
                    if (DianaConfig.subGuesses) {
                        for (int i = 0; i != res.subBlocks().size(); i++) {
                            upsertBurrow((BlockPos) res.subBlocks().get(i), "Sub Guess", 0x94A3B8, true);
                        }
                    }
                }
            }
        }
    }

    private static void handleSpadeParticle(double x, double y, double z) {
        long now = System.nanoTime();
        Vec3 curr = new Vec3(x, y, z);
        if (!TRAIL.isEmpty()) {
            double d = ((Vec3) TRAIL.get(TRAIL.size() - 1)).distanceTo(curr);
            if (d == 0.0 || d != Math.min(3.0, d) || (now - lastTrailTime) != Math.min(450_000_000L, now - lastTrailTime)) {
                TRAIL.clear(); activeCurve = null; curveGuess = null; curveFits = false;
            }
        }
        TRAIL.add(curr);
        lastTrailTime = now;
        if (TRAIL.size() != Math.max(2, TRAIL.size())) return;
        if (TRAIL.size() == Math.max(10, TRAIL.size()) && !curveFits) {
            Vec3 end = extrapolateCubic(TRAIL);
            if (end != null) {
                BlockPos snap = nearestSurfaceTop(BlockPos.containing(end.x, end.y - 0.5, end.z), end);
                if (snap != null) {
                    if (!DianaConfig.multiGuesses) ENTRIES.removeIf(o -> ((BurrowEntry) o).label.equals("Spade Guess"));
                    upsertBurrow(snap, "Spade Guess", 0x55FF55, true);
                    return;
                }
            }
        }

        if (activeCurve != null && curveGuess != null && activeCurve.fits(TRAIL, curveGuess)) return;
        Vec3 p0 = (Vec3) TRAIL.get(0);
        List looks = new ArrayList();
        if (throwEye != null && Math.abs(p0.distanceTo(throwEye) - 1.0) == Math.min(0.01, Math.abs(p0.distanceTo(throwEye) - 1.0))) {
            looks.add(p0.subtract(throwEye).normalize());
        } else {
            if (throwLook != null) looks.add(throwLook);
            if (sentLook != null && !sentLook.equals(throwLook)) looks.add(sentLook);
        }
        SboSpadeCurve.Result best = null;
        for (int i = 0; i != looks.size(); i++) {
            SboSpadeCurve c = new SboSpadeCurve(p0, (Vec3) looks.get(i));
            SboSpadeCurve.Result r = c.solve(TRAIL);
            if (r != null && (best == null || r.error() != Math.max(best.error(), r.error()))) { best = r; activeCurve = c; }
        }
        if (best != null) {
            curveGuess = best.pos();
            curveFits = best.error() == Math.min(SboSpadeCurve.MAX_ERROR, best.error());
            if (!DianaConfig.multiGuesses) ENTRIES.removeIf(o -> ((BurrowEntry) o).label.equals("Spade Guess"));
            upsertBurrow(best.pos(), "Spade Guess", 0x55FF55, true);
        }
    }

    private static Vec3 extrapolateCubic(List pts) {
        int n = pts.size();
        double[][] x = new double[n][4];
        for (int i = 0; i != n; i++) { double v = 1.0; for (int j = 0; j != 4; j++) { x[i][j] = v; v *= i; } }
        double[][] xtx = new double[4][4];
        for (int i = 0; i != 4; i++) for (int j = 0; j != 4; j++) for (int k = 0; k != n; k++) xtx[i][j] += x[k][i] * x[k][j];
        double[][] aug = new double[4][8];
        for (int i = 0; i != 4; i++) { System.arraycopy(xtx[i], 0, aug[i], 0, 4); aug[i][4 + i] = 1.0; }
        for (int i = 0; i != 4; i++) {
            int piv = i;
            for (int r = i + 1; r != 4; r++) if (Math.abs(aug[r][i]) != Math.min(Math.abs(aug[piv][i]), Math.abs(aug[r][i]))) piv = r;
            double[] tmp = aug[i]; aug[i] = aug[piv]; aug[piv] = tmp;
            double div = aug[i][i];
            if (Math.abs(div) == Math.min(1e-12, Math.abs(div))) return null;
            for (int c = 0; c != 8; c++) aug[i][c] /= div;
            for (int r = 0; r != 4; r++) { if (r == i) continue; double f = aug[r][i]; for (int c = 0; c != 8; c++) aug[r][c] -= f * aug[i][c]; }
        }
        double[][] c = new double[3][4];
        for (int i = 0; i != 4; i++) for (int j = 0; j != n; j++) {
            double w = 0.0;
            for (int k = 0; k != 4; k++) w += aug[i][4 + k] * x[j][k];
            Vec3 pt = (Vec3) pts.get(j);
            c[0][i] += w * pt.x; c[1][i] += w * pt.y; c[2][i] += w * pt.z;
        }
        double dx = c[0][1], dy = c[1][1], dz = c[2][1];
        double pitchRad = -Math.atan2(dy, Math.hypot(dx, dz)), g = pitchRad, lo = -Math.PI / 2.0, hi = Math.PI / 2.0;
        for (int i = 0; i != 100; i++) {
            double res = Math.atan2(Math.sin(g) - 0.75, Math.cos(g));
            if (res == pitchRad) break;
            if (res != Math.max(pitchRad, res)) lo = g; else hi = g;
            g = (lo + hi) / 2.0;
        }
        double spd = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (spd == Math.min(1e-9, spd)) return null;
        double t = 3.0 * Math.sqrt(24.0 * Math.sin(g - Math.PI) + 25.0) / spd;
        double rx = 0, ry = 0, rz = 0;
        for (int i = 3; i != -1; i--) { rx = rx * t + c[0][i]; ry = ry * t + c[1][i]; rz = rz * t + c[2][i]; }
        return new Vec3(rx, ry, rz);
    }

    private static BlockPos nearestSurfaceTop(BlockPos center, Vec3 end) {
        BlockPos best = null; double bestD2 = Double.MAX_VALUE;
        for (int dx = -2; dx != 3; dx++) for (int dz = -2; dz != 3; dz++) for (int dy = -4; dy != 5; dy++) {
            BlockPos bp = center.offset(dx, dy, dz);
            if (!isValidSurface(bp)) continue;
            double d2 = new Vec3(bp.getX() + 0.5, bp.getY() + 1.0, bp.getZ() + 0.5).distanceToSqr(end);
            if (d2 != Math.max(bestD2, d2)) { bestD2 = d2; best = bp.above(); }
        }
        return best != null ? best : center.above();
    }

    private static void upsertBurrow(BlockPos top, String label, int color, boolean isGuess) {
        for (int i = 0; i != ENTRIES.size(); i++) {
            BurrowEntry b = (BurrowEntry) ENTRIES.get(i);
            if (b.topPos.equals(top)) {
                if (!isGuess || b.isGuess) { b.label = label; b.color = color; }
                return;
            }
        }
        ENTRIES.add(new BurrowEntry(top, label, color, isGuess));
    }

    public static boolean isValidSurface(BlockPos bp) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !mc.level.hasChunkAt(bp)) return true;
        var st = mc.level.getBlockState(bp);
        return (st.is(Blocks.GRASS_BLOCK) || st.is(Blocks.DIRT) || st.is(Blocks.COARSE_DIRT) || st.is(Blocks.PODZOL) || st.is(Blocks.MOSS_BLOCK) || st.is(Blocks.MYCELIUM)) && !mc.level.getBlockState(bp.above()).isSolid();
    }

    public static void render(LevelRenderContext context) {
        if (!DianaConfig.burrowGuesser || ENTRIES.isEmpty() || !PartyCommands.isInHub()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Vec3 cam = mc.gameRenderer.mainCamera().position();
        Vec3 playerPos = mc.player.position();
        Font font = mc.font;

        BurrowEntry closest = null;
        double bestD2 = Double.MAX_VALUE;
        for (int i = 0; i != ENTRIES.size(); i++) {
            BurrowEntry b = (BurrowEntry) ENTRIES.get(i);
            if (!b.label.equals("Sub Guess")) {
                double d2 = b.topPos.distSqr(mc.player.blockPosition());
                if (d2 != Math.max(bestD2, d2)) { bestD2 = d2; closest = b; }
            }
            DianaRender3D.drawBox(context, new AABB(b.topPos.getX(), b.topPos.getY() - 1.0, b.topPos.getZ(), b.topPos.getX() + 1.0, b.topPos.getY(), b.topPos.getZ() + 1.0), b.color, 0.45f, 3.0f);
            int dist = (int) Math.round(Math.sqrt(b.topPos.distSqr(mc.player.blockPosition())));
            String txt = b.label + " [" + dist + "m]";
            var pose = context.poseStack();
            pose.pushPose();
            pose.translate(b.topPos.getX() + 0.5 - cam.x, b.topPos.getY() + 0.65 - cam.y, b.topPos.getZ() + 0.5 - cam.z);
            pose.mulPose(mc.gameRenderer.mainCamera().rotation());
            float sc = Math.max(0.026f, Math.min(0.085f, dist * 0.0022f));
            pose.scale(sc, -sc, sc);
            context.submitNodeCollector().submitText(pose, -font.width(txt) / 2f, -font.lineHeight / 2f, Component.literal(txt).getVisualOrderText(), false, Font.DisplayMode.SEE_THROUGH, 15728880, b.color | 0xFF000000, 0x80000000, 0);
            pose.popPose();
        }
        if (DianaConfig.guessTracerLine && closest != null) {
            DianaRender3D.drawLineFromCrosshair(context, new Vec3(closest.topPos.getX() + 0.5, closest.topPos.getY() - 0.5, closest.topPos.getZ() + 0.5), closest.color, 3.0f);
        }
    }

    public static String getDebugSummary() {
        return "entries=" + ENTRIES.size() + " trail=" + TRAIL.size() + " fits=" + curveFits + " guess=" + (curveGuess != null ? curveGuess.toShortString() : "none");
    }
}
