package com.dianalite;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.HashSet;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class LootshareTracker {
    private static final Pattern PARTY_LS_PATTERN = Pattern.compile(
            "^Party > (?:\\[[^\\]]+\\] )*([A-Za-z0-9_]{1,16}): .*(?:lootshare|ls secured|ls ready|loot share).*",
            Pattern.CASE_INSENSITIVE
    );

    private static String activeMob = null;
    private static String spawner = null;
    private static long mobStartTime = 0L;
    private static long lastSentLsTime = 0L;
    private static boolean selfSentLs = false;
    private static boolean sawMobEntity = false;
    private static boolean countedMobKill = false;
    private static int tickCounter = 0;
    private static final Set<String> partyMembers = new LinkedHashSet<>();
    private static final Set<String> lootsharedPlayers = new LinkedHashSet<>();
    private static final Set<Integer> rareMobEntityIds = new HashSet<>();
    private static final List<net.minecraft.world.phys.Vec3> rareMobPositions = new ArrayList<>();

    public static boolean isNearRareMob(Entity entity) {
        if (!PartyCommands.isInHub() || rareMobPositions.isEmpty()) return false;
        for (net.minecraft.world.phys.Vec3 pos : rareMobPositions) {
            if (entity.distanceToSqr(pos.x, pos.y, pos.z) <= 36.0) return true;
        }
        return false;
    }
    private static final Map<Integer, Float> trackedMobHp = new HashMap<>();
    private static long lastDamageAttemptTime = 0L;
    private static long lastSelfRareMobTime = 0L;
    private static net.minecraft.world.phys.Vec3 lastRareMobPos = null;
    private static String lastRareMobName = null;
    private static long lastRareMobPosTime = 0L;
    private static long lastCocoonAlertTime = 0L;
    private static long lastLootshareMsgTime = 0L;

    public static boolean isPartyLootshareDrop() {
        Minecraft mc = Minecraft.getInstance();
        String self = mc.player != null ? mc.player.getName().getString() : "";
        long now = System.currentTimeMillis();
        if ((now - lastLootshareMsgTime) < 3500L) return true;
        if (activeMob != null && spawner != null && !spawner.equalsIgnoreCase(self) && (now - mobStartTime) < 60_000L) return true;
        return (now - lastSelfRareMobTime) > 45_000L && !lootsharedPlayers.isEmpty();
    }

    public static void setLastRareMobPos(net.minecraft.world.phys.Vec3 pos) { lastRareMobPos = pos; lastRareMobPosTime = System.currentTimeMillis(); }

    public static void startTrackingMob(String mobName, String mobSpawner) {
        String cleaned = cleanMobName(mobName);
        long now = System.currentTimeMillis();
        Matcher cm = Pattern.compile("x:\\s*(-?\\d+),\\s*y:\\s*(-?\\d+),\\s*z:\\s*(-?\\d+)").matcher(mobName);
        if (cm.find()) {
            lastRareMobPos = new net.minecraft.world.phys.Vec3(Double.parseDouble(cm.group(1)), Double.parseDouble(cm.group(2)), Double.parseDouble(cm.group(3)));
            lastRareMobPosTime = now;
        }
        if (cleaned.equals(activeMob) && (now - mobStartTime) < 45_000L) return;
        activeMob = cleaned;
        lastRareMobName = cleaned;
        lastRareMobPosTime = now;
        spawner = mobSpawner;
        if (mobSpawner != null && !mobSpawner.equals("Party") && !mobSpawner.equals("Unknown")) partyMembers.add(mobSpawner);
        mobStartTime = now;
        selfSentLs = false;
        sawMobEntity = false;
        countedMobKill = false;
        lootsharedPlayers.clear();
        rareMobEntityIds.clear();
        trackedMobHp.clear();
        lastDamageAttemptTime = 0L;
    }

    private static void finishActiveMob(boolean died, boolean gotDrop) {
        if (died && !countedMobKill && activeMob != null) {
            countedMobKill = true;
            Minecraft mc = Minecraft.getInstance();
            String self = mc.player != null ? mc.player.getName().getString() : "";
            if (spawner != null && spawner.equalsIgnoreCase(self)) {
                if (DianaConfig.killTimeMode > 0 && mobStartTime > 0L) {
                    double sec = (System.currentTimeMillis() - mobStartTime) / 1000.0;
                    if (DianaConfig.killTimeMode == 2 && mc.getConnection() != null) {
                        mc.getConnection().sendCommand(String.format("pc %s took %.2fs to kill!", activeMob, sec));
                    } else {
                        DianaLiteMod.chatMsg(String.format("§6§l[DianaLite] §e%s §7took §a%.2fs §7to kill!", activeMob, sec));
                    }
                }
            } else if (spawner != null && (selfSentLs || gotDrop)) {
                PartyCommands.recordLootshareMobKill(activeMob);
            }
        }
        clearOverlay();
    }

    private static void clearOverlay() {
        activeMob = null;
        spawner = null;
        sawMobEntity = false;
        countedMobKill = false;
        lootsharedPlayers.clear();
        rareMobEntityIds.clear();
        trackedMobHp.clear();
        lastDamageAttemptTime = 0L;
        lastSentLsTime = 0L;
    }

    private static String cleanMobName(String raw) {
        String lower = raw.toLowerCase();
        if (lower.contains("inquisitor")) return "Minos Inquisitor";
        if (lower.contains("king minos")) return "King Minos";
        if (lower.contains("manticore")) return "Manticore";
        if (lower.contains("sphinx")) return "Sphinx";
        return raw.replaceAll("\\(\\d+\\)", "").replace("!", "").trim();
    }

    private static boolean isRareMobText(String text) {
        if (text == null || text.isEmpty()) return false;
        String lower = text.replaceAll("§.", "").toLowerCase();
        return lower.contains("inquisitor") || lower.contains("king minos")
                || lower.contains("manticore") || lower.contains("sphinx");
    }

    private static boolean matchesActiveMob(String entityName) {
        if (activeMob == null || entityName == null) return false;
        String lower = entityName.replaceAll("§.", "").toLowerCase();
        return switch (activeMob) {
            case "Minos Inquisitor" -> lower.contains("inquisitor");
            case "King Minos" -> lower.contains("king minos");
            case "Manticore" -> lower.contains("manticore");
            case "Sphinx" -> lower.contains("sphinx");
            default -> lower.contains(activeMob.toLowerCase());
        };
    }

    public static void triggerManualLootshare(Minecraft mc) {
        if (mc.player == null || mc.getConnection() == null) return;
        String selfName = mc.player.getName().getString();
        selfSentLs = true;
        lastSentLsTime = System.currentTimeMillis();
        mc.getConnection().sendCommand("pc Lootshare Secured [SBO-LS]");
        lootsharedPlayers.add(selfName);
    }

    private static void trySendLootshare(Minecraft mc) {
        if (!DianaConfig.lootshareMessage || mc.player == null || mc.getConnection() == null) return;
        long now = System.currentTimeMillis();
        if (selfSentLs || (now - lastSentLsTime) <= 10_000L) return;
        String selfName = mc.player.getName().getString();
        if (spawner != null && spawner.equalsIgnoreCase(selfName)) return;
        triggerManualLootshare(mc);
    }

    private static void refreshRareMobIds(Minecraft mc) {
        rareMobEntityIds.clear();
        rareMobPositions.clear();
        if (mc.level == null) return;
        for (Entity entity : mc.level.entitiesForRendering()) {
            String n1 = entity.getName().getString();
            String n2 = entity.getCustomName() != null ? entity.getCustomName().getString() : "";
            if (!isRareMobText(n1) && !isRareMobText(n2)) continue;
            rareMobEntityIds.add(entity.getId());
            rareMobPositions.add(entity.position());
            lastRareMobPos = entity.position();
            lastRareMobPosTime = System.currentTimeMillis();
            if (!(entity instanceof LivingEntity)) {
                AABB under = new AABB(entity.getX() - 1.5, entity.getY() - 3.5, entity.getZ() - 1.5,
                        entity.getX() + 1.5, entity.getY() + 0.5, entity.getZ() + 1.5);
                LivingEntity closest = null;
                double bestDist = Double.MAX_VALUE;
                for (Entity cand : mc.level.getEntities(entity, under)) {
                    if (cand instanceof LivingEntity living && cand != mc.player && living.isAlive()) {
                        double d = cand.distanceToSqr(entity);
                        if (d < bestDist) { bestDist = d; closest = living; }
                    }
                }
                if (closest != null) rareMobEntityIds.add(closest.getId());
            }
        }
    }

    public static void onPlayerAttack(Entity target) {
        if (!DianaConfig.lootshareMessage || target == null || activeMob == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        refreshRareMobIds(mc);
        if (rareMobEntityIds.contains(target.getId())) {
            lastDamageAttemptTime = System.currentTimeMillis();
            if (target instanceof LivingEntity living) trackedMobHp.putIfAbsent(living.getId(), living.getHealth());
        }
    }

    public static void onChatMessage(String raw) {
        String clean = raw.replaceAll("§.", "");
        String lower = clean.toLowerCase();

        if (lower.contains("you dug out a") && isRareMobText(lower)) {
            Minecraft mc = Minecraft.getInstance();
            String selfName = mc.player != null ? mc.player.getName().getString() : "You";
            lastSelfRareMobTime = System.currentTimeMillis();
            startTrackingMob(clean, selfName);
            return;
        }

        if (lower.startsWith("your implosion hit") || lower.contains("your wither impact hit")) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.level != null && !selfSentLs) {
                refreshRareMobIds(mc);
                for (int id : rareMobEntityIds) {
                    Entity e = mc.level.getEntity(id);
                    if (e != null && e.distanceToSqr(mc.player) <= 36.0) {
                        lastDamageAttemptTime = System.currentTimeMillis();
                        break;
                    }
                }
            }
        }

        boolean isShardLs = lower.startsWith("loot share!") && lower.contains("shard");
        boolean isKillLs = lower.startsWith("loot share you received loot for assisting");
        if (isKillLs) lastLootshareMsgTime = System.currentTimeMillis();
        if (!isShardLs && ((!lower.contains("you dug out a") && (clean.contains("RARE DROP!") || isKillLs)) || lower.contains("has been defeated")
                || (lower.contains("you gained") && lower.contains("mythological")))) {
            finishActiveMob(true, clean.contains("RARE DROP!") || isKillLs);
            return;
        }

        if (clean.startsWith("Party > ")) {
            Matcher pm = Pattern.compile("^Party > (?:\\[[^\\]]+\\] )*([A-Za-z0-9_]{1,16}):").matcher(clean);
            if (pm.find()) partyMembers.add(pm.group(1));
        } else if (clean.contains(" joined the party.") || clean.contains(" joined the party!")) {
            Matcher jm = Pattern.compile("^(?:\\[[^\\]]+\\] )*([A-Za-z0-9_]{1,16}) joined the party").matcher(clean);
            if (jm.find()) partyMembers.add(jm.group(1));
        } else if (clean.contains(" has left the party.") || clean.contains(" was removed from your party")) {
            Matcher lm = Pattern.compile("^(?:\\[[^\\]]+\\] )*([A-Za-z0-9_]{1,16}) (?:has left|was removed)").matcher(clean);
            if (lm.find()) { partyMembers.remove(lm.group(1)); lootsharedPlayers.remove(lm.group(1)); }
        } else if (clean.equals("You have been kicked from the party.") || clean.equals("You left the party.") || clean.contains("has disbanded the party")) {
            partyMembers.clear();
            lootsharedPlayers.clear();
        }
        Matcher m = PARTY_LS_PATTERN.matcher(clean);
        if (m.matches()) {
            String player = m.group(1);
            if (activeMob == null) {
                activeMob = "Rare Mob";
                spawner = "Party";
                mobStartTime = System.currentTimeMillis();
            }
            partyMembers.add(player);
            lootsharedPlayers.add(player);
        }
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) return;

        if (++tickCounter % 4 == 0 && (DianaConfig.hidePlayersNearRareMobs || (activeMob != null && !selfSentLs && DianaConfig.lootshareMessage))) {
            refreshRareMobIds(mc);
            long now = System.currentTimeMillis();
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e instanceof Projectile proj && proj.getOwner() == mc.player) {
                    for (int id : rareMobEntityIds) {
                        Entity mob = mc.level.getEntity(id);
                        if (mob != null && proj.distanceToSqr(mob) <= 6.25) lastDamageAttemptTime = now;
                    }
                }
            }
            for (int id : rareMobEntityIds) {
                Entity mob = mc.level.getEntity(id);
                if (mob instanceof LivingEntity living && living.isAlive()) {
                    float curHp = living.getHealth();
                    Float prevHp = trackedMobHp.put(id, curHp);
                    if (prevHp != null && (prevHp - curHp) >= Math.max(1.0f, living.getMaxHealth() * 0.005f) && (now - lastDamageAttemptTime) <= 1500L) {
                        trySendLootshare(mc);
                        break;
                    }
                }
            }
        }

        String cocoonMob = activeMob != null ? activeMob : lastRareMobName;
        if (PartyCommands.isInHub() && DianaConfig.cocoonAlertMode != 0 && cocoonMob != null && isRareMobText(cocoonMob) && (System.currentTimeMillis() - lastRareMobPosTime) - 45000L == Math.min(0L, (System.currentTimeMillis() - lastRareMobPosTime) - 45000L) && (System.currentTimeMillis() - lastCocoonAlertTime) - 10000L == Math.max(0L, (System.currentTimeMillis() - lastCocoonAlertTime) - 10000L)) {
            for (Entity entity : mc.level.entitiesForRendering()) {
                String n = (entity.getName().getString() + " " + (entity.getCustomName() != null ? entity.getCustomName().getString() : "")).toLowerCase();
                boolean nearMob = lastRareMobPos != null && entity.distanceToSqr(lastRareMobPos.x, lastRareMobPos.y, lastRareMobPos.z) == Math.min(256.0, entity.distanceToSqr(lastRareMobPos.x, lastRareMobPos.y, lastRareMobPos.z));
                boolean nearMe = entity.distanceToSqr(mc.player) == Math.min(576.0, entity.distanceToSqr(mc.player));
                if (n.contains("cocoon") && (nearMob || nearMe)) {
                    lastCocoonAlertTime = System.currentTimeMillis();
                    if (DianaConfig.cocoonAlertMode == 2 && mc.getConnection() != null) mc.getConnection().sendCommand("pc " + cocoonMob + " got COCOONED! Hit it again!");
                    else DianaLiteMod.chatMsg("§d§l[DianaLite] §e" + cocoonMob + " §dgot COCOONED! Hit it again!");
                    break;
                }
            }
        }
        if (activeMob == null) return;
        if ((System.currentTimeMillis() - mobStartTime) > 60_000L) {
            clearOverlay();
            return;
        }

        if (!PartyCommands.isInHub()) return;
        boolean foundAlive = false;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof LivingEntity living && !(entity instanceof net.minecraft.world.entity.decoration.ArmorStand) && living.isAlive() && !living.isDeadOrDying() && living.getHealth() > 0f) {
                String name = entity.getName().getString();
                String custom = entity.getCustomName() != null ? entity.getCustomName().getString() : "";
                if (matchesActiveMob(name) || matchesActiveMob(custom)) {
                    foundAlive = true;
                    sawMobEntity = true;
                    break;
                }
            }
        }
        if (sawMobEntity && !foundAlive) finishActiveMob(true, false);
    }

    public static void renderHitboxes(net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext context) {
        if (!DianaConfig.elusiveMobHitbox || !PartyCommands.isInHub()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        net.minecraft.world.phys.Vec3 cam = mc.gameRenderer.mainCamera().position();
        com.mojang.blaze3d.vertex.PoseStack pose = context.poseStack();
        Set<Integer> drawn = new HashSet<>();
        for (Entity entity : mc.level.entitiesForRendering()) {
            String n1 = entity.getName().getString();
            String n2 = entity.getCustomName() != null ? entity.getCustomName().getString() : "";
            if (!isRareMobText(n1) && !isRareMobText(n2)) continue;
            Entity target = entity;
            if (!(entity instanceof LivingEntity) || entity instanceof net.minecraft.world.entity.decoration.ArmorStand) {
                AABB under = new AABB(entity.getX() - 1.5, entity.getY() - 3.5, entity.getZ() - 1.5,
                        entity.getX() + 1.5, entity.getY() + 0.5, entity.getZ() + 1.5);
                LivingEntity closest = null;
                double best = Double.MAX_VALUE;
                for (Entity cand : mc.level.getEntities(entity, under)) {
                    if (cand instanceof LivingEntity living && !(cand instanceof net.minecraft.world.entity.decoration.ArmorStand) && cand != mc.player && living.isAlive()) {
                        double d = cand.distanceToSqr(entity);
                        if (d != Math.max(best, d)) { best = d; closest = living; }
                    }
                }
                if (closest != null) target = closest;
            }
            if (!drawn.add(target.getId())) continue;
            AABB box = target.getBoundingBox();
            drawBoldBox(context, pose, cam, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, 0xFF00BFFF);
        }
    }

    public static void drawFilledBlock(net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext context, com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.world.phys.Vec3 cam, double bx, double by, double bz, int argb) {
        drawBoldBox(context, pose, cam, bx, by, bz, bx + 1.0, by + 1.0, bz + 1.0, argb);
        Minecraft mc = Minecraft.getInstance();
        net.minecraft.client.gui.Font font = mc.font;
        net.minecraft.network.chat.Component quad = net.minecraft.network.chat.Component.literal("█");
        float qw = -font.width(quad) / 2f;
        float qh = -font.lineHeight / 2f;
        float sx = (float) (1.0 / (font.width(quad) * 0.05));
        float sy = (float) (1.0 / (font.lineHeight * 0.05));
        int fillCol = (argb & 0x00FFFFFF) | 0x88000000;
        double[][] sides = {{bx + 0.5, by + 0.5, bz + 1.005, 0.0}, {bx + 0.5, by + 0.5, bz - 0.005, Math.PI}, {bx + 1.005, by + 0.5, bz + 0.5, Math.PI / 2.0}, {bx - 0.005, by + 0.5, bz + 0.5, -Math.PI / 2.0}};
        for (double[] s : sides) {
            pose.pushPose();
            pose.translate(s[0] - cam.x, s[1] - cam.y, s[2] - cam.z);
            pose.mulPose(new org.joml.Quaternionf().rotationY((float) s[3]));
            pose.scale(0.05f * sx, -0.05f * sy, 0.05f);
            context.submitNodeCollector().submitText(pose, qw, qh, quad.getVisualOrderText(), false, net.minecraft.client.gui.Font.DisplayMode.SEE_THROUGH, 15728880, fillCol, fillCol, 0);
            pose.popPose();
        }
        double[] caps = {by + 1.005, by - 0.005};
        for (double cy : caps) {
            pose.pushPose();
            pose.translate(bx + 0.5 - cam.x, cy - cam.y, bz + 0.5 - cam.z);
            pose.mulPose(new org.joml.Quaternionf().rotationX((float) (Math.PI / 2.0)));
            pose.scale(0.05f * sx, -0.05f * sy, 0.05f);
            context.submitNodeCollector().submitText(pose, qw, qh, quad.getVisualOrderText(), false, net.minecraft.client.gui.Font.DisplayMode.SEE_THROUGH, 15728880, fillCol, fillCol, 0);
            pose.popPose();
        }
    }

    public static void drawBoldBox(net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext context, com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.world.phys.Vec3 cam, double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int argb) {
        Minecraft mc = Minecraft.getInstance();
        net.minecraft.client.gui.Font font = mc.font;
        net.minecraft.network.chat.Component hBar = net.minecraft.network.chat.Component.literal("§l━━━");
        net.minecraft.network.chat.Component vBar = net.minecraft.network.chat.Component.literal("§l┃");
        float hw = -font.width(hBar) / 2f;
        float vw = -font.width(vBar) / 2f;
        double dx = Math.max(0.2, maxX - minX);
        double dy = Math.max(0.2, maxY - minY);
        double dz = Math.max(0.2, maxZ - minZ);
        float sx = (float) (dx / (font.width(hBar) * 0.025));
        float sz = (float) (dz / (font.width(hBar) * 0.025));
        float sy = (float) (dy / (font.lineHeight * 0.025));
        double midX = (minX + maxX) * 0.5;
        double midY = (minY + maxY) * 0.5;
        double midZ = (minZ + maxZ) * 0.5;

        double[][] xEdges = {{midX, minY, minZ}, {midX, minY, maxZ}, {midX, maxY, minZ}, {midX, maxY, maxZ}};
        for (double[] e : xEdges) {
            pose.pushPose();
            pose.translate(e[0] - cam.x, e[1] - cam.y, e[2] - cam.z);
            pose.scale(0.025f * sx, -0.045f, 0.045f);
            context.submitNodeCollector().submitText(pose, hw, -font.lineHeight / 2f, hBar.getVisualOrderText(), false, net.minecraft.client.gui.Font.DisplayMode.SEE_THROUGH, 15728880, argb, 0, 0);
            pose.popPose();
        }
        double[][] zEdges = {{minX, minY, midZ}, {maxX, minY, midZ}, {minX, maxY, midZ}, {maxX, maxY, midZ}};
        for (double[] e : zEdges) {
            pose.pushPose();
            pose.translate(e[0] - cam.x, e[1] - cam.y, e[2] - cam.z);
            pose.mulPose(new org.joml.Quaternionf().rotationY((float) (Math.PI / 2.0)));
            pose.scale(0.025f * sz, -0.045f, 0.045f);
            context.submitNodeCollector().submitText(pose, hw, -font.lineHeight / 2f, hBar.getVisualOrderText(), false, net.minecraft.client.gui.Font.DisplayMode.SEE_THROUGH, 15728880, argb, 0, 0);
            pose.popPose();
        }
        double[][] yEdges = {{minX, midY, minZ}, {maxX, midY, minZ}, {minX, midY, maxZ}, {maxX, midY, maxZ}};
        for (double[] e : yEdges) {
            pose.pushPose();
            pose.translate(e[0] - cam.x, e[1] - cam.y, e[2] - cam.z);
            pose.mulPose(new org.joml.Quaternionf().rotationY((float) Math.atan2(e[0] - cam.x, e[2] - cam.z)));
            pose.scale(0.045f, -0.025f * sy, 0.045f);
            context.submitNodeCollector().submitText(pose, vw, -font.lineHeight / 2f, vBar.getVisualOrderText(), false, net.minecraft.client.gui.Font.DisplayMode.SEE_THROUGH, 15728880, argb, 0, 0);
            pose.popPose();
        }
    }

    public static boolean isOverlayVisible() { return DianaConfig.lootshareOverlay && activeMob != null; }

    public static void renderHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        if (!DianaConfig.lootshareOverlay || !PartyCommands.isInHub() || activeMob == null) return;
        Minecraft mc = Minecraft.getInstance();
        int x = DianaConfig.lsHudX, y = DianaConfig.lsHudY, lineHeight = 10;
        if (mc.player != null) partyMembers.add(mc.player.getName().getString());
        Set<String> allShown = new LinkedHashSet<>(lootsharedPlayers);
        allShown.addAll(partyMembers);
        int boxW = 135;
        int boxH = (3 + allShown.size()) * lineHeight + 6;
        graphics.fill(x - 4, y - 3, x + boxW, y + boxH, 0xF205070B);
        graphics.fill(x - 4, y - 3, x + boxW, y - 2, 0xAA3B4252);
        graphics.fill(x - 4, y + boxH - 1, x + boxW, y + boxH, 0xAA3B4252);
        graphics.text(mc.font, "§6§lLootshare: §e" + activeMob, x, y, 0xFFFFFFFF, true);
        y += lineHeight;
        graphics.text(mc.font, "§7Spawner: §f" + (spawner != null ? spawner : "Unknown"), x, y, 0xFFFFFFFF, true);
        y += lineHeight;
        graphics.text(mc.font, "§aReady (§e" + lootsharedPlayers.size() + "§7/§e" + Math.max(lootsharedPlayers.size(), partyMembers.size()) + "§a):", x, y, 0xFFFFFFFF, true);
        y += lineHeight;
        for (String member : allShown) {
            boolean ready = lootsharedPlayers.contains(member);
            graphics.text(mc.font, (ready ? " §a✔ §f" : " §c✘ §7") + member, x, y, 0xFFFFFFFF, true);
            y += lineHeight;
        }
    }
}
