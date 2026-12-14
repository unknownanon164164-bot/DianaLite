package com.dianalite;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import java.util.*;
import java.util.regex.*;

public class WaypointManager {
    private static final Pattern COORD_PATTERN = Pattern.compile(
            "(?:Party > |Co-op > |From )?(?:\\[.*?\\] )?([A-Za-z0-9_]{1,16})?:?.*?x:\\s*(-?\\d+),?\\s*y:\\s*(-?\\d+),?\\s*z:\\s*(-?\\d+)(.*)",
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
        Matcher m = COORD_PATTERN.matcher(clean);
        if (!m.find()) return;
        String sender = m.group(1) != null ? m.group(1) : "Chat";
        int x = Integer.parseInt(m.group(2));
        int y = Integer.parseInt(m.group(3));
        int z = Integer.parseInt(m.group(4));
        String tail = m.group(5) != null ? m.group(5).toLowerCase() : "";
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && sender.equalsIgnoreCase(mc.player.getName().getString())) return;
        BlockPos pos = new BlockPos(x, y, z);
        String mobName = detectRareMob(clean.toLowerCase() + " " + tail);
        if (mobName != null) {
            WAYPOINTS.removeIf(e -> e.pos.distSqr(pos) < 9);
            WAYPOINTS.add(new Waypoint(pos, mobName + " (" + sender + ")", getMobColor(mobName)));
            LootshareTracker.startTrackingMob(mobName, sender);
        } else {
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

    public static void render(WorldRenderContext context) {
        if (WAYPOINTS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || context.matrixStack() == null || context.consumers() == null) return;
        PoseStack pose = context.matrixStack();
        Vec3 cam = context.camera().getPosition();
        MultiBufferSource consumers = context.consumers();
        for (Waypoint wp : WAYPOINTS) {
            pose.pushPose();
            pose.translate(-cam.x, -cam.y, -cam.z);
            float r = ((wp.color >> 16) & 0xFF) / 255f, g = ((wp.color >> 8) & 0xFF) / 255f, b = (wp.color & 0xFF) / 255f;
            VertexConsumer lines = consumers.getBuffer(RenderType.lines());
            LevelRenderer.renderLineBox(pose, lines, new AABB(wp.pos), r, g, b, 1.0f);
            LevelRenderer.renderLineBox(pose, lines, new AABB(wp.pos.getX() + 0.35, wp.pos.getY(), wp.pos.getZ() + 0.35, wp.pos.getX() + 0.65, wp.pos.getY() + 120, wp.pos.getZ() + 0.65), r, g, b, 0.6f);
            pose.popPose();
            double dist = Math.sqrt(mc.player.blockPosition().distSqr(wp.pos));
            double wx = wp.pos.getX() + 0.5 - cam.x, wy = wp.pos.getY() + 1.6 - cam.y, wz = wp.pos.getZ() + 0.5 - cam.z;
            double actual = Math.sqrt(wx * wx + wy * wy + wz * wz);
            if (actual > 40.0) { double ratio = 40.0 / actual; wx *= ratio; wy *= ratio; wz *= ratio; }
            float scale = (float) (0.025 * Math.max(1.0, Math.min(actual, 40.0) / 8.0));
            pose.pushPose();
            pose.translate(wx, wy, wz);
            pose.mulPose(context.camera().rotation());
            pose.scale(scale, -scale, scale);
            String text = wp.label + " §e[" + (int) dist + "m]";
            mc.font.drawInBatch(text, -mc.font.width(text) / 2f, 0, wp.color, true, pose.last().pose(), consumers, Font.DisplayMode.SEE_THROUGH, 0x80000000, 15728880);
            pose.popPose();
        }
    }
}
