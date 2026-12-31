package com.dianalite;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.DeltaTracker;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import java.util.*;

public class MobTracker {
    public record MatchedEntity(int entityId, String matchedName, int rgb, boolean boxGlow, boolean tracer) {}
    private static final List<MatchedEntity> ACTIVE = new ArrayList<>();
    private static int scanTicks = 0;
    private static final Set<Integer> ALERTED_IDS = new HashSet<>();
    private static String bannerText = "";
    private static int bannerRgb = 0xFF80DF;
    private static long bannerUntil = 0L;

    public static List<String> scanNearbyMobNames(Minecraft mc) {
        Set<String> found = new LinkedHashSet<>();
        if (mc.level == null || mc.player == null) return List.of();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof ArmorStand as && as.hasCustomName()) {
                String clean = cleanMobTag(as.getCustomName().getString());
                if (!clean.isEmpty()) found.add(clean);
            }
        }
        return new ArrayList<>(found);
    }

    private static String cleanMobTag(String raw) {
        String s = raw.replaceAll("§.", "").replaceAll("\\[Lv\\d+\\]\\s*", "").trim();
        s = s.replaceAll("\\s+[\\d.,]+[kKmMbB]?/[\\d.,]+[kKmMbB]?❤.*$", "").replaceAll("\\s+[\\d.,]+[kKmMbB]?❤.*$", "").trim();
        if (s.length() < 3 || s.startsWith("+") || s.contains("CLICK") || s.contains("Spawned by") || s.contains("Hits")) return "";
        return s;
    }

    private static MobTrackConfig.TrackedMob matchTracked(String text, List<MobTrackConfig.TrackedMob> tracked) {
        String lower = text.replaceAll("§.", "").toLowerCase(Locale.ROOT);
        for (MobTrackConfig.TrackedMob tm : tracked) {
            if ((tm.boxGlow || tm.tracer || tm.alert) && lower.contains(tm.name.toLowerCase(Locale.ROOT))) return tm;
        }
        return null;
    }

    public static void tick(Minecraft mc) {
        if (!MobTrackConfig.enabled || mc.level == null || mc.player == null) { ACTIVE.clear(); return; }
        if (++scanTicks < 3) return;
        scanTicks = 0;

        List<MobTrackConfig.TrackedMob> tracked = MobTrackConfig.getActiveList();
        if (tracked.isEmpty()) { ACTIVE.clear(); return; }

        List<LivingEntity> livings = new ArrayList<>();
        List<ArmorStand> tags = new ArrayList<>();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player) continue;
            if (e instanceof ArmorStand as) { if (as.hasCustomName()) tags.add(as); }
            else if (e instanceof LivingEntity le && le.isAlive()) livings.add(le);
        }

        List<MatchedEntity> next = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();

        for (ArmorStand as : tags) {
            MobTrackConfig.TrackedMob hit = matchTracked(as.getCustomName().getString(), tracked);
            if (hit == null) continue;
            LivingEntity best = null;
            double bestDist = 6.0;
            for (LivingEntity le : livings) {
                double dx = le.getX() - as.getX(), dz = le.getZ() - as.getZ(), dy = as.getY() - le.getY();
                if (dy >= -1.0 && dy <= 6.5) {
                    double d = Math.hypot(dx, dz);
                    if (d < bestDist) { bestDist = d; best = le; }
                }
            }
            if (best != null && seen.add(best.getId())) {
                next.add(new MatchedEntity(best.getId(), hit.name, hit.rgb(), hit.boxGlow, hit.tracer));
                if (hit.alert && ALERTED_IDS.add(best.getId())) triggerAlert(mc, hit.name, hit.rgb());
            }
        }

        for (LivingEntity le : livings) {
            if (seen.contains(le.getId())) continue;
            String name = le.hasCustomName() ? le.getCustomName().getString() : le.getType().getDescription().getString();
            MobTrackConfig.TrackedMob hit = matchTracked(name, tracked);
            if (hit != null && seen.add(le.getId())) {
                next.add(new MatchedEntity(le.getId(), hit.name, hit.rgb(), hit.boxGlow, hit.tracer));
                if (hit.alert && ALERTED_IDS.add(le.getId())) triggerAlert(mc, hit.name, hit.rgb());
            }
        }

        ACTIVE.clear();
        ACTIVE.addAll(next);
    }

    private static void triggerAlert(Minecraft mc, String mobName, int rgb) {
        bannerText = "§e§l⚠ §f" + mobName + " §aNearby!";
        bannerRgb = rgb;
        bannerUntil = System.currentTimeMillis() + 3000L;
        if (mc.player != null) mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f, 1.15f);
    }

    public static void renderHud(GuiGraphicsExtractor g, DeltaTracker delta) {
        if (!MobTrackConfig.enabled || System.currentTimeMillis() > bannerUntil || bannerText.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        int sw = mc.getWindow().getGuiScaledWidth();
        int tw = mc.font.width(bannerText) + 16;
        int bx = (sw - tw) / 2, by = 52;
        g.fill(bx, by, bx + tw, by + 18, 0xCC0D1017);
        g.fill(bx, by, bx + 2, by + 18, 0xFF000000 | bannerRgb);
        g.centeredText(mc.font, bannerText, sw / 2, by + 5, 0xFFFFFFFF);
    }

    public static void render(LevelRenderContext ctx) {
        if (!MobTrackConfig.enabled || ACTIVE.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        for (MatchedEntity m : ACTIVE) {
            Entity e = mc.level.getEntity(m.entityId);
            if (e == null || !e.isAlive()) continue;
            AABB box = e.getBoundingBox().inflate(0.08);
            if (m.boxGlow) DianaRender3D.drawHitbox(ctx, box, m.rgb, 2.5f);
            if (m.tracer) DianaRender3D.drawLineFromCrosshair(ctx, box.getCenter(), m.rgb, 2.0f);
        }
    }
}
