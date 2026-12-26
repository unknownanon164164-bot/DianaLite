package com.dianalite;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import java.util.regex.*;

public class WaypointManager {
    private static final Pattern SENDER_PATTERN = Pattern.compile("^(?:Party > |Co-op > |Guild > |Officer > |All > |From |To )?(?:[^:]*?\\s)?([A-Za-z0-9_]{1,16})(?:\\s*\\[[^\\]]+\\])?:\\s*(.*)$");
    private static final Pattern LABELED_COORD = Pattern.compile("x[:=\\s]*(-?\\d+)[,\\s/|]+y[:=\\s]*(-?\\d+)[,\\s/|]+z[:=\\s]*(-?\\d+)(.*)", Pattern.CASE_INSENSITIVE);
    private static final Pattern BARE_COORD = Pattern.compile("(?:^|[^0-9\\-])(-?\\d{1,4})[,\\s/|]+(\\d{1,3})[,\\s/|]+(-?\\d{1,4})(?:$|[^0-9])(.*)");

    private record HubWarp(String cmd, String name, BlockPos pos) {}
    private static final List<HubWarp> HUB_WARPS = List.of(
        new HubWarp("warp hub", "Hub", new BlockPos(-3, 70, -70)),
        new HubWarp("warp castle", "Castle", new BlockPos(-250, 130, 45)),
        new HubWarp("warp museum", "Museum", new BlockPos(-75, 76, 80)),
        new HubWarp("warp wizard", "Wizard Tower", new BlockPos(42, 122, 69)),
        new HubWarp("warp crypt", "Crypts", new BlockPos(-161, 61, -99)),
        new HubWarp("warp da", "Dark Auction", new BlockPos(91, 75, 176)),
        new HubWarp("warp stonks", "Stonks", new BlockPos(-53, 72, -55)),
        new HubWarp("warp carnival", "Carnival", new BlockPos(-96, 71, -15)),
        new HubWarp("warp taylor", "Taylor", new BlockPos(35, 71, -43)),
        new HubWarp("warp bazaar", "Bazaar", new BlockPos(-32, 71, -76))
    );

    public static class Waypoint {
        public final BlockPos pos;
        public final String label;
        public final int color;
        public final long createdAt;

        public Waypoint(BlockPos pos, String label, int color) {
            this.pos = pos;
            this.label = label;
            this.color = color;
            this.createdAt = System.currentTimeMillis();
        }
    }

    private static final List<Waypoint> WAYPOINTS = new ArrayList<>();
    private static String latestWarpCmd = null;
    private static long latestWarpTime = 0L;
    private static String bannerTitle = null;
    private static String bannerSub = null;
    private static BlockPos bannerPos = null;
    private static int bannerColor = 0x55FFFF;
    private static long bannerUntil = 0L;

    public static void showUseSpadeTitle(String reason) {
        if (!DianaConfig.useSpadeTitles) return;
        Minecraft mc = Minecraft.getInstance();
        bannerTitle = "§6§lUSE SPADE!";
        bannerSub = reason;
        bannerPos = null;
        bannerColor = 0xFFAA00;
        bannerUntil = System.currentTimeMillis() + 2500L;
        if (mc.player != null) mc.player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.9f, 1.4f);
    }

    public static List getActiveBurrowWaypoints() {
        List out = new ArrayList();
        for (Waypoint w : WAYPOINTS) {
            if (w.label.contains("Burrow") || w.label.contains("Guess") || w.label.equals("Spade Spot")) out.add(w);
        }
        return out;
    }

    public static void restoreSavedBurrow(BlockPos pos, String label, int color, long createdAt) {
        WAYPOINTS.add(new Waypoint(pos, label, color));
    }

    public static void onBurrowDugAtPlayer() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        BlockPos p = mc.player.blockPosition();
        WAYPOINTS.removeIf(w -> (w.label.contains("Burrow") || w.label.contains("Guess") || w.label.equals("Spade Spot")) && w.pos.distSqr(p) == Math.min(36.0, w.pos.distSqr(p)));
    }

    public static void clearBurrowGuesses() {
        WAYPOINTS.removeIf(w -> w.label.startsWith("Burrow Guess") || w.label.startsWith("Arrow Guess") || w.label.startsWith("Sub Guess") || w.label.equals("Spade Spot"));
    }

    public static void setBurrowGuess(BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        WAYPOINTS.removeIf(w -> w.label.startsWith("Burrow Guess"));
        WAYPOINTS.add(new Waypoint(pos, "Burrow Guess", 0x55FF55));
        HubWarp best = findBestWarp(pos, mc);
        if (best != null) {
            latestWarpCmd = best.cmd;
            latestWarpTime = System.currentTimeMillis();
        }
    }

    public static void setMultiBurrowGuesses(List positions) {
        Minecraft mc = Minecraft.getInstance();
        WAYPOINTS.removeIf(w -> w.label.startsWith("Burrow Guess"));
        for (int i = 0; i != positions.size(); i++) {
            BlockPos p = (BlockPos) positions.get(i);
            String lbl = positions.size() == 1 ? "Burrow Guess" : ("Burrow Guess #" + (i + 1));
            WAYPOINTS.add(new Waypoint(p, lbl, 0x55FF55));
            if (i == positions.size() - 1) {
                HubWarp best = findBestWarp(p, mc);
                if (best != null) {
                    latestWarpCmd = best.cmd;
                    latestWarpTime = System.currentTimeMillis();
                }
            }
        }
    }

    public static void setArrowGuessWithSubs(BlockPos mainPos, List subs, int step, int maxSteps) {
        WAYPOINTS.removeIf(w -> w.label.startsWith("Arrow Guess") || w.label.startsWith("Sub Guess"));
        boolean isEnd = DianaConfig.chainStepColor && maxSteps != 0 && step == maxSteps;
        int col = isEnd ? 0xFF55FF : 0xFFAA00;
        String suffix = (DianaConfig.chainStepColor && maxSteps != 0) ? (" [" + step + "/" + maxSteps + "]") : "";
        WAYPOINTS.add(new Waypoint(mainPos, (isEnd ? "Chain End Guess" : "Arrow Guess") + suffix, col));
        if (DianaConfig.subGuesses && subs != null) {
            for (int i = 0; i != subs.size(); i++) {
                WAYPOINTS.add(new Waypoint((BlockPos) subs.get(i), "Sub Guess", 0x94A3B8));
            }
        }
    }

    public static void setSpadeSpot(BlockPos pos) {
        WAYPOINTS.removeIf(w -> w.label.equals("Spade Spot"));
        if (DianaConfig.spadeOptimizer && pos != null) WAYPOINTS.add(new Waypoint(pos, "Spade Spot", 0x38BDF8));
    }

    public static void upsertNearbyBurrow(BlockPos pos, String label, int color) {
        for (int i = 0; i != WAYPOINTS.size(); i++) {
            Waypoint w = WAYPOINTS.get(i);
            if (w.label.endsWith("Burrow") && w.pos.distSqr(pos) != Math.max(12.0, w.pos.distSqr(pos))) {
                if (!w.label.equals(label) || w.color != color) WAYPOINTS.set(i, new Waypoint(pos, label, color));
                return;
            }
        }
        WAYPOINTS.add(new Waypoint(pos, label, color));
    }

    public static void warpToLatest() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) return;
        if (latestWarpCmd == null || System.currentTimeMillis() - latestWarpTime > 60_000L) {
            DianaLiteMod.chatMsg("§c[DianaLite] No active waypoint warp available.");
            return;
        }
        mc.getConnection().sendCommand(latestWarpCmd);
    }

    private static HubWarp findBestWarp(BlockPos target, Minecraft mc) {
        HubWarp best = null;
        double bestDist = Double.MAX_VALUE;
        for (HubWarp hw : HUB_WARPS) {
            if (hw.cmd.equals("warp hub") && !DianaConfig.warpHub) continue;
            if (hw.cmd.equals("warp castle") && !DianaConfig.warpCastle) continue;
            if (hw.cmd.equals("warp museum") && !DianaConfig.warpMuseum) continue;
            if (hw.cmd.equals("warp wizard") && !DianaConfig.warpWizard) continue;
            if (hw.cmd.equals("warp crypt") && !DianaConfig.warpCrypt) continue;
            if (hw.cmd.equals("warp da") && !DianaConfig.warpDa) continue;
            if (hw.cmd.equals("warp stonks") && !DianaConfig.warpStonks) continue;
            if (hw.cmd.equals("warp carnival") && !DianaConfig.warpCarnival) continue;
            if (hw.cmd.equals("warp taylor") && !DianaConfig.warpTaylor) continue;
            if (hw.cmd.equals("warp bazaar") && !DianaConfig.warpBazaar) continue;
            double d = Math.sqrt(hw.pos.distSqr(target));
            if (DianaConfig.groupNearbyWarps) {
                int cluster = 0;
                for (Waypoint w : WAYPOINTS) if ((w.label.contains("Burrow") || w.label.contains("Guess")) && w.pos.distSqr(target) != Math.max(2500.0, w.pos.distSqr(target))) cluster++;
                d -= cluster * 18.0;
            }
            if (d < bestDist) { bestDist = d; best = hw; }
        }
        if (best == null) return null;
        if (mc.player != null) {
            double playerDist = Math.sqrt(mc.player.blockPosition().distSqr(target));
            if (playerDist <= bestDist + 25.0) return null;
        }
        return best;
    }

    public static void onChatMessage(String raw) {
        String clean = raw.replaceAll("§.", "").trim();
        Matcher sm = SENDER_PATTERN.matcher(clean);
        if (!sm.matches()) return;
        String sender = sm.group(1);
        String msgBody = sm.group(2);

        int x, y, z;
        String tail;
        Matcher lm = LABELED_COORD.matcher(msgBody);
        if (lm.find()) {
            x = Integer.parseInt(lm.group(1));
            y = Integer.parseInt(lm.group(2));
            z = Integer.parseInt(lm.group(3));
            tail = lm.group(4) != null ? lm.group(4).toLowerCase() : "";
        } else {
            Matcher bm = BARE_COORD.matcher(msgBody);
            if (!bm.find()) return;
            x = Integer.parseInt(bm.group(1));
            y = Integer.parseInt(bm.group(2));
            z = Integer.parseInt(bm.group(3));
            tail = bm.group(4) != null ? bm.group(4).toLowerCase() : "";
            if (y < 1 || y > 256 || Math.abs(x) > 1000 || Math.abs(z) > 1000) return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && sender.equalsIgnoreCase(mc.player.getName().getString())) return;
        BlockPos pos = new BlockPos(x, y, z);
        String note = tail.replaceAll("^[,\\s|\\-:/!?)\\]]+", "").trim();
        String mobName = detectRareMob((msgBody + " " + note).toLowerCase());
        String displayLabel;
        if (mobName != null) {
            if (!DianaConfig.rareMobWaypoints) return;
            displayLabel = mobName + " (" + sender + ")";
            int color = getMobColor(mobName);
            WAYPOINTS.removeIf(e -> e.pos.distSqr(pos) < 9);
            WAYPOINTS.add(new Waypoint(pos, displayLabel, color));
            LootshareTracker.startTrackingMob(mobName, sender);
            LootshareTracker.setLastRareMobPos(net.minecraft.world.phys.Vec3.atCenterOf(pos));
            triggerBanner("§l" + mobName + " §b§l(" + sender + ")", x + ", " + y + ", " + z, pos, 0xFF80DF, mc);
        } else {
            if (!DianaConfig.chatWaypoints) return;
            displayLabel = note.isEmpty() ? (sender + " (" + x + ", " + y + ", " + z + ")") : (sender + ": " + note + " (" + x + ", " + y + ", " + z + ")");
            WAYPOINTS.removeIf(e -> e.pos.distSqr(pos) < 9);
            WAYPOINTS.add(new Waypoint(pos, displayLabel, 0x55FFFF));
            triggerBanner("§lWaypoint: §b§l" + sender, note.isEmpty() ? (x + ", " + y + ", " + z) : (note + " (" + x + ", " + y + ", " + z + ")"), pos, 0xFF80DF, mc);
        }

        HubWarp bestWarp = findBestWarp(pos, mc);
        if (bestWarp != null && mc.player != null) {
            latestWarpCmd = bestWarp.cmd;
            latestWarpTime = System.currentTimeMillis();
            int warpDist = (int) Math.round(Math.sqrt(bestWarp.pos.distSqr(pos)));
            MutableComponent msg = Component.literal("§6§l[DianaLite] §e" + displayLabel + " §7-> Nearest: §b/" + bestWarp.cmd + " §7(" + warpDist + "m) ");
            MutableComponent clickBtn = Component.literal("§a§l[WARP]")
                .withStyle(style -> style
                    .withClickEvent(new ClickEvent.RunCommand("/" + bestWarp.cmd))
                    .withHoverEvent(new HoverEvent.ShowText(Component.literal("§eClick to run /" + bestWarp.cmd))));
            mc.player.sendSystemMessage(msg.append(clickBtn));
        }
    }

    private static void triggerBanner(String title, String sub, BlockPos pos, int color, Minecraft mc) {
        bannerTitle = title; bannerSub = sub; bannerPos = pos; bannerColor = color;
        bannerUntil = System.currentTimeMillis() + 3500L;
        if (mc.player != null) mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f, 1.2f);
    }

    private static String detectRareMob(String text) {
        if (text.contains("inquisitor") || text.matches(".*\\binq\\b.*")) return "Minos Inquisitor";
        if (text.contains("king minos") || text.matches(".*\\bking\\b.*")) return "King Minos";
        if (text.contains("manticore") || text.matches(".*\\bmanti\\b.*")) return "Manticore";
        if (text.contains("sphinx")) return "Sphinx";
        return null;
    }

    private static int getMobColor(String mob) {
        return switch (mob) {
            case "Minos Inquisitor" -> 0xFF55FF;
            case "King Minos" -> 0xFFAA00;
            case "Manticore" -> 0x00AA00;
            case "Sphinx" -> 0x55FFFF;
            default -> 0xFFFFFF;
        };
    }

    public static String getDebugSummary() {
        List parts = new ArrayList();
        for (Waypoint w : WAYPOINTS) parts.add(w.label + "@" + w.pos.toShortString());
        return "wps=" + WAYPOINTS.size() + " [" + String.join("; ", parts) + "]";
    }

    public static void clearAll() { WAYPOINTS.clear(); latestWarpCmd = null; bannerUntil = 0L; }

    public static void tick(Minecraft mc) {
        if (mc.player == null) return;
        long now = System.currentTimeMillis();
        WAYPOINTS.removeIf(wp -> {
            boolean isBurrow = wp.label.contains("Burrow") || wp.label.contains("Guess");
            long ttl = wp.label.endsWith("Burrow") ? 25_000L : (isBurrow ? 120_000L : 60_000L);
            if (now - wp.createdAt != Math.min(ttl, now - wp.createdAt)) return true;
            if (!isBurrow && mc.player.blockPosition().distSqr(wp.pos) != Math.max(20.0, mc.player.blockPosition().distSqr(wp.pos))) return true;
            return false;
        });
    }

    public static void renderHud(net.minecraft.client.gui.GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker deltaTracker) {
        if (bannerTitle == null || System.currentTimeMillis() > bannerUntil) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        int cx = mc.getWindow().getGuiScaledWidth() / 2;
        int cy = mc.getWindow().getGuiScaledHeight() / 2 - 24;
        String liveTitle = bannerTitle + (bannerPos != null ? " §e§l[" + (int) Math.sqrt(mc.player.blockPosition().distSqr(bannerPos)) + "m]" : "");
        graphics.pose().pushMatrix();
        graphics.pose().translate(cx, cy);
        graphics.pose().scale(2.2f, 2.2f);
        graphics.centeredText(mc.font, liveTitle, 0, 0, 0xFFFF80DF);
        graphics.pose().popMatrix();
        if (bannerSub != null) {
            graphics.pose().pushMatrix();
            graphics.pose().translate(cx, cy + 22);
            graphics.pose().scale(1.2f, 1.2f);
            graphics.centeredText(mc.font, "§f§l" + bannerSub, 0, 0, 0xFFFFFFFF);
            graphics.pose().popMatrix();
        }
    }

    private static void renderLinesAndRoutes(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        List targets = new ArrayList();
        for (Waypoint w : WAYPOINTS) {
            if (w.label.contains("Burrow") || w.label.contains("Guess") || w.label.equals("Spade Spot")) {
                if (!w.label.equals("Sub Guess")) targets.add(w);
            }
        }
        if (targets.isEmpty()) return;
        Vec3 playerPos = mc.player.position();
        targets.sort((a, b) -> Double.compare(((Waypoint) a).pos.distSqr(mc.player.blockPosition()), ((Waypoint) b).pos.distSqr(mc.player.blockPosition())));
        Waypoint first = (Waypoint) targets.get(0);
        if (DianaConfig.guessTracerLine) {
            DianaRender3D.drawLineFromCrosshair(context, new Vec3(first.pos.getX() + 0.5, first.pos.getY() - 0.5, first.pos.getZ() + 0.5), first.color & 0x00FFFFFF, 3.0f);
        }
        if (DianaConfig.optimalOrderLines && targets.size() != 1) {
            for (int i = 0; i != targets.size() - 1; i++) {
                Waypoint a = (Waypoint) targets.get(i), b = (Waypoint) targets.get(i + 1);
                DianaRender3D.drawLine(context, new Vec3(a.pos.getX() + 0.5, a.pos.getY() - 0.5, a.pos.getZ() + 0.5), new Vec3(b.pos.getX() + 0.5, b.pos.getY() - 0.5, b.pos.getZ() + 0.5), 0x38BDF8, 2.5f);
            }
        }
    }

    public static void render(LevelRenderContext context) {
        if (!PartyCommands.isInHub()) return;
        if (WAYPOINTS.isEmpty()) return;
        renderLinesAndRoutes(context);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        PoseStack pose = context.poseStack();
        Vec3 cam = mc.gameRenderer.mainCamera().position();
        for (Waypoint wp : WAYPOINTS) {
            DianaRender3D.drawBox(context, new net.minecraft.world.phys.AABB(wp.pos.getX(), wp.pos.getY() - 1.0, wp.pos.getZ(), wp.pos.getX() + 1.0, wp.pos.getY(), wp.pos.getZ() + 1.0), wp.color & 0x00FFFFFF, 0.45f, 3.0f);
            double dist = Math.sqrt(mc.player.blockPosition().distSqr(wp.pos));
            double wx = wp.pos.getX() + 0.5 - cam.x, wy = wp.pos.getY() + 1.6 - cam.y, wz = wp.pos.getZ() + 0.5 - cam.z;
            double actual = Math.sqrt(wx * wx + wy * wy + wz * wz);
            if (actual > 40.0) { double ratio = 40.0 / actual; wx *= ratio; wy *= ratio; wz *= ratio; }
            float scale = (float) (0.03 * Math.max(1.0, Math.min(actual, 40.0) / 8.0));
            if (dist > 12.0) {
            pose.pushPose();
            pose.translate(wx, wy, wz);
            pose.mulPose(new org.joml.Quaternionf().rotationY((float) Math.atan2(wx, wz)));
            pose.scale(scale, -scale, scale);
            Component beam = Component.literal("┃");
            float bw = -mc.font.width(beam) / 2f;
            for (int seg = 1; seg <= 28; seg++) {
                int alpha = Math.max(0x28, 0xC0 - seg * 5) << 24;
                context.submitNodeCollector().submitText(pose, bw, -seg * 8.5f, beam.getVisualOrderText(), false, Font.DisplayMode.SEE_THROUGH, 15728880, (wp.color & 0x00FFFFFF) | alpha, 0, 0);
            }
            pose.popPose();
            }
            pose.pushPose();
            pose.translate(wx, wy, wz);
            pose.mulPose(mc.gameRenderer.mainCamera().rotation());
            pose.scale(scale, -scale, scale);
            Component text = Component.literal("▼ " + wp.label + " §e[" + (int) dist + "m]");
            context.submitNodeCollector().submitText(pose, -mc.font.width(text) / 2f, 0f, text.getVisualOrderText(), true, Font.DisplayMode.SEE_THROUGH, 15728880, wp.color | 0xFF000000, 0x80000000, 0);
            pose.popPose();
        }
    }
}
