package com.dianalite;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;

public class SafariHighlighter {
    private static class HighlightTarget {
        final Vec3 pos;
        final String label;
        final int color;

        HighlightTarget(Vec3 pos, String label, int color) {
            this.pos = pos;
            this.label = label;
            this.color = color;
        }
    }

    private static final List<HighlightTarget> TARGETS = new ArrayList<>();

    public static void tick(Minecraft mc) {
        TARGETS.clear();
        if (mc.level == null || mc.player == null) return;
        if (!DianaConfig.hideonfloorHighlight && !DianaConfig.duplicoFinder) return;

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity.distanceToSqr(mc.player) > 3600.0) continue; // 60-block scan radius

            String customName = entity.getCustomName() != null ? entity.getCustomName().getString().toLowerCase() : "";

            // 1. Direct name match (if server exposes entity name tag)
            if (DianaConfig.hideonfloorHighlight && customName.contains("hideonfloor")) {
                TARGETS.add(new HighlightTarget(entity.position(), "Hideonfloor", 0x55FF55));
                continue;
            }
            if (DianaConfig.duplicoFinder && customName.contains("duplico")) {
                TARGETS.add(new HighlightTarget(entity.position(), "Duplico", 0xFFAA00));
                continue;
            }

            // 2. Disguised Shulker critters (Hideonfloor = Green/Lime Shulker; Duplico = non-purple/non-yellow Shulker)
            if (entity instanceof Shulker shulker && !shulker.isInvisible()) {
                DyeColor color = shulker.getColor();
                if (DianaConfig.hideonfloorHighlight && (color == DyeColor.GREEN || color == DyeColor.LIME)) {
                    TARGETS.add(new HighlightTarget(entity.position(), "Hideonfloor", 0x55FF55));
                } else if (DianaConfig.duplicoFinder && color != DyeColor.PURPLE && color != DyeColor.YELLOW && color != DyeColor.GREEN && color != DyeColor.LIME) {
                    TARGETS.add(new HighlightTarget(entity.position(), "Duplico", 0xFFAA00));
                }
                continue;
            }

            // 3. Disguised BlockDisplay critters (Hideonfloor mimics grass/moss/dirt; Duplico mimics Haunted biome blocks)
            if (entity instanceof Display.BlockDisplay blockDisplay) {
                BlockState state = blockDisplay.getBlockState();
                if (state == null || state.isAir()) continue;
                if (state.is(Blocks.GOLD_BLOCK) || state.is(Blocks.PURPLE_SHULKER_BOX)) continue; // Ignore Gimmiegold / Hideonwall

                boolean isFloorBlock = state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.PODZOL);
                if (DianaConfig.hideonfloorHighlight && isFloorBlock) {
                    TARGETS.add(new HighlightTarget(entity.position(), "Hideonfloor", 0x55FF55));
                } else if (DianaConfig.duplicoFinder && !isFloorBlock) {
                    TARGETS.add(new HighlightTarget(entity.position(), "Duplico", 0xFFAA00));
                }
            }
        }
    }

    public static void render(LevelRenderContext context) {
        if (TARGETS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        PoseStack pose = context.poseStack();
        Vec3 cam = mc.gameRenderer.mainCamera().position();

        for (HighlightTarget target : TARGETS) {
            double dist = Math.sqrt(mc.player.position().distanceToSqr(target.pos));
            double wx = target.pos.x - cam.x;
            double wy = target.pos.y + 1.2 - cam.y;
            double wz = target.pos.z - cam.z;
            double actual = Math.sqrt(wx * wx + wy * wy + wz * wz);
            if (actual > 40.0) {
                double ratio = 40.0 / actual;
                wx *= ratio;
                wy *= ratio;
                wz *= ratio;
            }
            float scale = (float) (0.028 * Math.max(1.0, Math.min(actual, 40.0) / 8.0));
            pose.pushPose();
            pose.translate(wx, wy, wz);
            pose.mulPose(mc.gameRenderer.mainCamera().rotation());
            pose.scale(scale, -scale, scale);
            Component text = Component.literal("▼ " + target.label + " §e[" + (int) dist + "m]");
            context.submitNodeCollector().submitText(
                    pose,
                    -mc.font.width(text) / 2f,
                    0f,
                    text.getVisualOrderText(),
                    true,
                    Font.DisplayMode.SEE_THROUGH,
                    15728880,
                    target.color | 0xFF000000,
                    0x80000000,
                    0
            );
            pose.popPose();
        }
    }
}
