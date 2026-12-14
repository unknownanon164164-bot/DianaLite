package com.dianalite;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class SafariHighlighter {
    private static final double MAX_DIST_SQR = 3600.0; // 60 blocks
    private static final double DROP_DIST_SQR = 1024.0; // 32 blocks

    private record Target(Vec3 pos, String label, int color) {}
    private static final List<Target> TARGETS = new ArrayList<>();

    // Flat primitive double array [x0, y0, z0, x1, y1, z1, ...] — zero object allocations
    private static double[] candidateCoords = new double[96];
    private static int candidateCount = 0;

    private static final Set<Integer> ALERTED_SPARKLING_IDS = new HashSet<>();
    private static final Map<Long, int[]> PARTICLE_CLUSTERS = new LinkedHashMap<>();

    private static String bannerText = null;
    private static long bannerExpireMs = 0L;

    public static void tick(Minecraft mc) {
        TARGETS.clear();
        candidateCount = 0;
        if (mc.level == null || mc.player == null) {
            ALERTED_SPARKLING_IDS.clear();
            PARTICLE_CLUSTERS.clear();
            bannerText = null;
            return;
        }

        if (ALERTED_SPARKLING_IDS.size() > 64) {
            ALERTED_SPARKLING_IDS.clear();
        }

        boolean checkFloor = DianaConfig.hideonfloorHighlight;
        boolean checkDuplico = DianaConfig.duplicoFinder;
        Vec3 playerPos = mc.player.position();

        List<Vec3> floorSeen = checkFloor ? new ArrayList<>() : null;
        List<Vec3> duplicoSeen = checkDuplico ? new ArrayList<>() : null;

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity == mc.player || !entity.isAlive()) continue;

            double distSqr = entity.distanceToSqr(mc.player);
            if (distSqr > MAX_DIST_SQR) continue;

            Vec3 pos = entity.position();
            String rawName = extractCleanName(entity);
            String lowerName = rawName != null ? rawName.toLowerCase() : "";

            // 1. Sparkling Critter via CustomName OR TextDisplay (always active)
            if (lowerName.contains("sparkling")) {
                String cleanLabel = rawName.isEmpty() ? "Sparkling Critter" : rawName;
                TARGETS.add(new Target(pos.add(0, entity.getBbHeight() + 0.65, 0), cleanLabel, 0xFFFF55FF));
                triggerSparklingAlert(mc, entity.getId(), cleanLabel, pos.x, pos.y, pos.z, playerPos);
                continue;
            }

            // 2. Floor Drops (String ItemEntity within 32 blocks)
            if (distSqr <= DROP_DIST_SQR && entity instanceof ItemEntity itemEntity) {
                if (itemEntity.getItem().is(Items.STRING)) {
                    TARGETS.add(new Target(pos.add(0, 0.55, 0), "Drop", 0xFF55FFFF));
                }
                continue;
            }

            // 3. Hideonfloor & Duplico detection + candidate tracking for particle-only Sparkling critters
            boolean isFloor = false;
            boolean isDuplico = false;

            if (lowerName.contains("hideonfloor")) {
                isFloor = true;
            } else if (lowerName.contains("duplico")) {
                isDuplico = true;
            } else if (entity instanceof Shulker shulker && !shulker.isInvisible()) {
                DyeColor color = shulker.getColor();
                if (color == DyeColor.GREEN || color == DyeColor.LIME) {
                    isFloor = true;
                } else if (color != DyeColor.YELLOW && color != DyeColor.PURPLE) {
                    isDuplico = true;
                }
            } else if (entity instanceof Display.BlockDisplay blockDisplay) {
                BlockState state = blockDisplay.getBlockState();
                if (state != null && !state.isAir()) {
                    if (isFloorBlock(state)) {
                        isFloor = true;
                    } else if (!isIgnoredGoldBlock(state)) {
                        isDuplico = true;
                    }
                }
            }

            if ((isFloor || isDuplico || lowerName.contains("hideyho") || lowerName.contains("hideon") || lowerName.contains("rockmite"))
                    && candidateCount + 3 <= candidateCoords.length) {
                candidateCoords[candidateCount++] = pos.x;
                candidateCoords[candidateCount++] = pos.y;
                candidateCoords[candidateCount++] = pos.z;
            }

            if (isFloor && checkFloor && !isNearAny(pos, floorSeen, 6.25)) {
                floorSeen.add(pos);
                TARGETS.add(new Target(pos.add(0, entity.getBbHeight() + 0.4, 0), "Hideonfloor", 0xFF55FF55));
            } else if (isDuplico && checkDuplico && !isNearAny(pos, duplicoSeen, 6.25)) {
                duplicoSeen.add(pos);
                TARGETS.add(new Target(pos.add(0, entity.getBbHeight() + 0.4, 0), "Duplico", 0xFFFFAA00));
            }
        }
    }

    /** Zero-allocation primitive particle handler called by ClientPacketListenerMixin. */
    public static void onSparkleParticle(double x, double y, double z) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || candidateCount == 0) return;

        Vec3 pPos = mc.player.position();
        double dxp = x - pPos.x, dyp = y - pPos.y, dzp = z - pPos.z;
        if (dxp * dxp + dyp * dyp + dzp * dzp > MAX_DIST_SQR) return;

        boolean nearCritter = false;
        for (int i = 0; i < candidateCount; i += 3) {
            double dx = candidateCoords[i] - x;
            double dy = candidateCoords[i + 1] - y;
            double dz = candidateCoords[i + 2] - z;
            if (dx * dx + dy * dy + dz * dz <= 6.25) {
                nearCritter = true;
                break;
            }
        }
        if (!nearCritter) return;

        int now = (int) (System.currentTimeMillis() & 0x7FFFFFFF);
        long cellKey = (((long) Math.floor(x * 0.5)) & 0xFFFFFL)
                | ((((long) Math.floor(y * 0.5)) & 0xFFFFFL) << 20)
                | ((((long) Math.floor(z * 0.5)) & 0xFFFFFL) << 40);

        Iterator> it = PARTICLE_CLUSTERS.entrySet().iterator();
        while (it.hasNext()) {
            if (now - it.next().getValue()[1] > 1200) it.remove();
        }

        int[] state = PARTICLE_CLUSTERS.computeIfAbsent(cellKey, k -> new int[]{0, now});
        state[0]++;
        state[1] = now;

        if (state[0] == 3) {
            int syntheticId = (int) (cellKey ^ (cellKey >>> 32));
            triggerSparklingAlert(mc, syntheticId, "Sparkling Disguised Critter", x, y, z, pPos);
        }
    }

    private static void triggerSparklingAlert(Minecraft mc, int alertKey, String label, double tx, double ty, double tz, Vec3 playerPos) {
        if (!ALERTED_SPARKLING_IDS.add(alertKey)) return;

        double dx = tx - playerPos.x, dy = ty - playerPos.y, dz = tz - playerPos.z;
        int dist = (int) Math.round(Math.sqrt(dx * dx + dy * dy + dz * dz));
        bannerText = "✦ " + label.toUpperCase() + " (" + dist + "m) ✦";
        bannerExpireMs = System.currentTimeMillis() + 5000L;

        mc.player.playSound(SoundEvents.PLAYER_LEVELUP, 1.0f, 1.35f);
        mc.player.sendSystemMessage(Component.literal(
                "§d§l[DianaLite] ✦ SPARKLING CRITTER! §f" + label + " §e(" + dist + "m away)"));
    }

    public static void renderHud(GuiGraphicsExtractor graphics) {
        if (bannerText == null) return;
        if (System.currentTimeMillis() > bannerExpireMs) {
            bannerText = null;
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int screenW = graphics.guiWidth();
        int screenH = graphics.guiHeight();
        int textW = font.width(bannerText);
        int x = (screenW - textW) / 2;
        int y = (screenH / 2) - 34;

        graphics.fill(x - 6, y - 4, x + textW + 6, y + 12, 0xAA1A001A);
        graphics.text(font, bannerText, x, y, 0xFFFF55FF, true);
    }

    public static void renderWorld(LevelRenderContext context) {
        if (TARGETS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        Vec3 camPos = mc.gameRenderer.mainCamera().position();
        Vec3 playerPos = mc.player.position();
        Font font = mc.font;

        for (Target t : TARGETS) {
            int dist = (int) Math.round(t.pos.distanceTo(playerPos));
            String text = t.label + " [" + dist + "m]";
            Vec3 rel = t.pos.subtract(camPos);

            context.poseStack().pushPose();
            context.poseStack().translate(rel.x, rel.y, rel.z);
            context.poseStack().mulPose(mc.gameRenderer.mainCamera().rotation());
            context.poseStack().scale(0.028f, -0.028f, 0.028f);

            float xOffset = -font.width(text) / 2.0f;
            context.submitNodeCollector().submitText(
                    context.poseStack(),
                    xOffset,
                    0.0f,
                    Component.literal(text).getVisualOrderText(),
                    false,
                    Font.DisplayMode.SEE_THROUGH,
                    15728880,
                    t.color,
                    0x80000000,
                    0
            );
            context.poseStack().popPose();
        }
    }

    private static String extractCleanName(Entity entity) {
        Component raw = null;
        if (entity.hasCustomName() && entity.getCustomName() != null) {
            raw = entity.getCustomName();
        } else if (entity instanceof Display.TextDisplay textDisplay && textDisplay.getText() != null) {
            raw = textDisplay.getText();
        }
        if (raw == null) return null;
        return raw.getString().replaceAll("§.", "").trim();
    }

    private static boolean isNearAny(Vec3 pos, List<Vec3> list, double threshSqr) {
        for (Vec3 other : list) {
            if (other.distanceToSqr(pos) <= threshSqr) return true;
        }
        return false;
    }

    private static boolean isFloorBlock(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK)
                || state.is(Blocks.MOSS_BLOCK)
                || state.is(Blocks.DIRT)
                || state.is(Blocks.PODZOL);
    }

    private static boolean isIgnoredGoldBlock(BlockState state) {
        return state.is(Blocks.GOLD_BLOCK)
                || state.is(Blocks.RAW_GOLD_BLOCK)
                || state.is(Blocks.YELLOW_CONCRETE)
                || state.is(Blocks.YELLOW_TERRACOTTA);
    }
}
