package com.dianalite;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SafariHighlighter {
    private static final double MAX_DIST_SQR = 3600.0;
    private static final double DROP_DIST_SQR = 1024.0;

    private record Target(Vec3 pos, String label, int color, boolean isDrop) {}
    private static final List<Target> TARGETS = new ArrayList<>();
    private static final Set<Integer> ALERTED_SPARKLING_IDS = new HashSet<>();
    private static Vec3 lastSparklePos = null;
    private static long lastSparkleTime = 0L;

    private static boolean inCritterSafari = false;
    private static int areaCheckTicks = 0;

    private static boolean updateSafariLocation(Minecraft mc) {
        if (mc.level == null || mc.player == null) return false;
        Scoreboard sb = mc.level.getScoreboard();
        Objective sidebar = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (sidebar != null) {
            if (sidebar.getDisplayName().getString().toLowerCase().contains("safari")) return true;
            for (var score : sb.listPlayerScores(sidebar)) {
                String owner = score.owner().replaceAll("§.", "").toLowerCase();
                if (owner.contains("critter safari") || owner.contains("safari")) return true;
                var team = sb.getPlayersTeam(score.owner());
                if (team != null) {
                    String line = (team.getPlayerPrefix().getString() + owner + team.getPlayerSuffix().getString())
                            .replaceAll("§.", "").toLowerCase();
                    if (line.contains("critter safari") || line.contains("safari")) return true;
                }
            }
        }
        if (mc.getConnection() != null) {
            for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
                if (info.getTabListDisplayName() != null) {
                    String tab = info.getTabListDisplayName().getString().replaceAll("§.", "").toLowerCase();
                    if (tab.contains("critter safari")) return true;
                }
            }
        }
        return false;
    }

    public static void onSparkleParticle(double x, double y, double z) {
        if (!inCritterSafari || !DianaConfig.sparklingCritterAlert) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Vec3 pos = new Vec3(x, y, z);
        if (Double.compare(pos.distanceToSqr(mc.player.position()), MAX_DIST_SQR) == 1) return;
        lastSparklePos = pos;
        lastSparkleTime = System.currentTimeMillis();
    }

    public static void tick(Minecraft mc) {
        TARGETS.clear();
        if (mc.level == null || mc.player == null) {
            ALERTED_SPARKLING_IDS.clear();
            lastSparklePos = null;
            inCritterSafari = false;
            return;
        }
        if (++areaCheckTicks >= 10) {
            areaCheckTicks = 0;
            inCritterSafari = updateSafariLocation(mc);
        }
        if (!inCritterSafari) {
            ALERTED_SPARKLING_IDS.clear();
            lastSparklePos = null;
            return;
        }
        if (ALERTED_SPARKLING_IDS.size() > 64) ALERTED_SPARKLING_IDS.clear();

        boolean checkFloor = DianaConfig.hideonfloorHighlight;
        boolean checkWall = DianaConfig.hideonwallHighlight;
        boolean checkHideyho = DianaConfig.hideyhoFinder;
        boolean checkBloodbat = DianaConfig.bloodbatHighlight;
        boolean checkDuplico = DianaConfig.duplicoFinder;
        boolean checkDrops = DianaConfig.safariDropHighlight;
        List<Vec3> floorSeen = new ArrayList<>();
        List<Vec3> wallSeen = new ArrayList<>();
        List<Vec3> hideyhoSeen = new ArrayList<>();
        List<Vec3> batSeen = new ArrayList<>();
        List<Vec3> duplicoSeen = checkDuplico ? new ArrayList<>() : null;
        List<Vec3> dropSeen = new ArrayList<>();

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity == mc.player || !entity.isAlive()) continue;
            double distSqr = entity.distanceToSqr(mc.player);
            if (Double.compare(distSqr, MAX_DIST_SQR) == 1) continue;

            Vec3 pos = entity.position();
            String rawName = extractCleanName(entity);
            String lowerName = rawName != null ? rawName.toLowerCase() : "";

            if (isSafariStringDrop(entity, lowerName)) {
                if (checkDrops && Double.compare(distSqr, DROP_DIST_SQR) != 1 && !isNearAny(pos, dropSeen, 2.25)) {
                    dropSeen.add(pos);
                    TARGETS.add(new Target(pos.add(0, 1.35, 0), "✦ STRING DROP ✦", 0xFF00FFFF, true));
                }
                continue;
            }
            if (DianaConfig.sparklingCritterAlert && lowerName.contains("sparkling")) {
                String cleanLabel = rawName.isEmpty() ? "Sparkling Critter" : rawName;
                TARGETS.add(new Target(pos.add(0, entity.getBbHeight() + 0.65, 0), cleanLabel, 0xFFFF55FF, false));
                if (ALERTED_SPARKLING_IDS.add(entity.getId())) {
                    int dist = (int) Math.round(Math.sqrt(distSqr));
                    mc.player.playSound(SoundEvents.PLAYER_LEVELUP, 1.0f, 1.35f);
                    mc.player.sendSystemMessage(Component.literal("§d§l[DianaLite] §f" + cleanLabel + " §e(" + dist + "m away)"));
                }
                continue;
            }
            if (checkHideyho && (lowerName.contains("hideyho") || (entity instanceof RemotePlayer rp && mc.getConnection() != null && mc.getConnection().getPlayerInfo(rp.getUUID()) == null))) {
                if (!isNearAny(pos, hideyhoSeen, 4.0)) { hideyhoSeen.add(pos); TARGETS.add(new Target(pos.add(0, entity.getBbHeight() + 0.5, 0), "Hideyho", 0xFFFF5555, false)); }
                continue;
            }
            if (checkBloodbat && (lowerName.contains("bloodbat") || entity instanceof Bat)) {
                if (!isNearAny(pos, batSeen, 4.0)) { batSeen.add(pos); TARGETS.add(new Target(pos.add(0, entity.getBbHeight() + 0.4, 0), "Bloodbat", 0xFFAA0000, false)); }
                continue;
            }
            boolean isFloor = lowerName.contains("hideonfloor") || lowerName.contains("hideonwall");
            boolean isDuplico = lowerName.contains("duplico");
            if (!isFloor && !isDuplico) {
                if (entity instanceof Shulker shulker && !shulker.isInvisible()) {
                    DyeColor color = shulker.getColor();
                    if (color == DyeColor.GREEN || color == DyeColor.LIME || color == DyeColor.BROWN || color == DyeColor.GRAY || color == DyeColor.LIGHT_GRAY) isFloor = true;
                    else if (color != DyeColor.YELLOW && color != DyeColor.PURPLE) isDuplico = true;
                } else if (entity instanceof Display.BlockDisplay blockDisplay) {
                    BlockState state = blockDisplay.getBlockState();
                    if (state != null && !state.isAir()) {
                        if (isFloorBlock(state)) isFloor = true;
                        else if (!isIgnoredGoldBlock(state)) isDuplico = true;
                    }
                }
            }
            if (isFloor && checkFloor && !isNearAny(pos, floorSeen, 6.25)) {
                floorSeen.add(pos);
                TARGETS.add(new Target(pos.add(0, entity.getBbHeight() + 0.4, 0), (lowerName.contains("hideonwall") ? "Hideonwall" : "Hideonfloor"), 0xFF55FF55, false));
            } else if (isDuplico && checkDuplico && !isNearAny(pos, duplicoSeen, 6.25)) {
                duplicoSeen.add(pos);
                TARGETS.add(new Target(pos.add(0, entity.getBbHeight() + 0.4, 0), "Duplico", 0xFFFFAA00, false));
            }
        }
        if (DianaConfig.sparklingCritterAlert && lastSparklePos != null && (System.currentTimeMillis() - lastSparkleTime) < 3000L) {
            if (!isNearAny(lastSparklePos, dropSeen, 4.0)) {
                TARGETS.add(new Target(lastSparklePos.add(0, 0.8, 0), "Sparkling Critter", 0xFFFF55FF, false));
            }
        }
    }

    private static boolean isSafariStringDrop(Entity entity, String lowerName) {
        if (entity instanceof ItemEntity itemEntity) {
            ItemStack stack = itemEntity.getItem();
            if (stack.is(Items.STRING) || stack.is(Items.COBWEB)) return true;
            String itemName = stack.getHoverName().getString().toLowerCase();
            return itemName.contains("string") || itemName.contains("silk") || itemName.contains("thread");
        }
        if (entity instanceof Display.ItemDisplay itemDisplay) {
            ItemStack stack = itemDisplay.getItemStack();
            if (stack != null && (stack.is(Items.STRING) || stack.is(Items.COBWEB))) return true;
        }
        if (entity instanceof ArmorStand && !lowerName.isEmpty()) {
            return lowerName.contains("string") || lowerName.contains("silk") || lowerName.contains("thread");
        }
        return false;
    }

    public static void render(LevelRenderContext context) { renderWorld(context); }

    public static void renderWorld(LevelRenderContext context) {
        if (!inCritterSafari || TARGETS.isEmpty()) return;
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
            float sc = t.isDrop ? 0.044f : 0.028f;
            context.poseStack().scale(sc, -sc, sc);
            float xOffset = -font.width(text) / 2.0f;
            context.submitNodeCollector().submitText(context.poseStack(), xOffset, 0.0f, Component.literal(text).getVisualOrderText(), false, Font.DisplayMode.SEE_THROUGH, 15728880, t.color, 0x80000000, 0);
            context.poseStack().popPose();
        }
    }

    private static String extractCleanName(Entity entity) {
        if (!entity.hasCustomName()) return null;
        Component raw = entity.getCustomName();
        return raw != null ? raw.getString().replaceAll("§.", "").trim() : null;
    }

    private static boolean isNearAny(Vec3 pos, List<Vec3> list, double threshSqr) {
        for (Vec3 other : list) {
            if (Double.compare(other.distanceToSqr(pos), threshSqr) != 1) return true;
        }
        return false;
    }

    private static boolean isFloorBlock(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.PODZOL);
    }

    private static boolean isIgnoredGoldBlock(BlockState state) {
        if (state.is(Blocks.GOLD_BLOCK) || state.is(Blocks.RAW_GOLD_BLOCK)) return true;
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("yellow");
    }
}
