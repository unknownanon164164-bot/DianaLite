package com.dianalite;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import java.util.regex.*;

public class WaypointManager {
    private static final Pattern SENDER_PATTERN = Pattern.compile(
            "^(?:Party > |Co-op > |Guild > |From )?(?:\\[[^\\]]+\\] )*([A-Za-z0-9_]{1,16}):"
    );
    private static final Pattern COORD_PATTERN = Pattern.compile(
            "x:\\s*(-?\\d+),?\\s*y:\\s*(-?\\d+),?\\s*z:\\s*(-?\\d+)(.*)",
            Pattern.CASE_INSENSITIVE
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

    public static void onChatMessage(String raw) {
        String clean = raw.replaceAll("§.", "");
        Matcher cm = COORD_PATTERN.matcher(clean);
        if (!cm.find()) return;

        Matcher sm = SENDER_PATTERN.matcher(clean);
        String sender = sm.find() ? sm.group(1) : "Chat";

        int x = Integer.parseInt(cm.group(1));
        int y = Integer.parseInt(cm.group(2));
        int z = Integer.parseInt(cm.group(3));
        String tail = cm.group(4) != null ? cm.group(4).toLowerCase() : "";

        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && sender.equalsIgnoreCase(mc.player.getName().getString())) return;

        BlockPos pos = new BlockPos(x, y, z);
        String mobName = detectRareMob(clean.toLowerCase() + " " + tail);
        if (mobName != null) {
            if (!DianaConfig.rareMobWaypoints) return;
            WAYPOINTS.removeIf(e -> e.pos.distSqr(pos) < 9);
            WAYPOINTS.add(new Waypoint(pos, mobName + " (" + sender + ")", getMobColor(mobName)));
            LootshareTracker.startTrackingMob(mobName, sender);
        } else {
            if (!DianaConfig.chatWaypoints) return;
            WAYPOINTS.removeIf(e -> e.pos.distSqr(pos) < 9);
            WAYPOINTS.add(new Waypoint(pos, sender + " (" + x + ", " + y + ", " + z + ")", 0x55FFFF));
        }
    }

    private static String detectRareMob(String text) {
        if (text.contains("inquisitor")) return "Minos Inquisitor";
        if (text.contains("king minos")) return "King Minos";
        if (text.contains("manticore")) return "Manticore";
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

    public static void clearAll() { WAYPOINTS.clear(); }

    public static void tick(Minecraft mc) {
        if (mc.player == null) return;
        long now = System.currentTimeMillis();
        WAYPOINTS.removeIf(wp -> now - wp.createdAt > 60_000L || Math.sqrt(mc.player.blockPosition().distSqr(wp.pos)) < 4.5);
    }

    public static void render(LevelRenderContext context) {
        if (WAYPOINTS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        PoseStack pose = context.poseStack();
        Vec3 cam = mc.gameRenderer.mainCamera().position();
        for (Waypoint wp : WAYPOINTS) {
            double dist = Math.sqrt(mc.player.blockPosition().distSqr(wp.pos));
            double wx = wp.pos.getX() + 0.5 - cam.x, wy = wp.pos.getY() + 1.6 - cam.y, wz = wp.pos.getZ() + 0.5 - cam.z;
            double actual = Math.sqrt(wx * wx + wy * wy + wz * wz);
            if (actual > 40.0) { double ratio = 40.0 / actual; wx *= ratio; wy *= ratio; wz *= ratio; }
            float scale = (float) (0.03 * Math.max(1.0, Math.min(actual, 40.0) / 8.0));
            pose.pushPose();
            pose.translate(wx, wy, wz);
            pose.mulPose(mc.gameRenderer.mainCamera().rotation());
            pose.scale(scale, -scale, scale);
            Component text = Component.literal("▼ " + wp.label + " §e[" + (int) dist + "m]");
            context.submitNodeCollector().submitText(
                    pose,
                    -mc.font.width(text) / 2f,
                    0f,
                    text.getVisualOrderText(),
                    true,
                    Font.DisplayMode.SEE_THROUGH,
                    15728880,
                    wp.color | 0xFF000000,
                    0x80000000,
                    0
            );
            pose.popPose();
        }
    }
}
