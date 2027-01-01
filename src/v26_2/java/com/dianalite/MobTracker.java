package com.dianalite;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import java.util.*;

public class MobTracker {
    public record MatchedEntity(int entityId, boolean isTagFallback, String matchedName, int rgb, boolean boxGlow, boolean tracer) {}
    private static final List<MatchedEntity> ACTIVE = new ArrayList<>();
    private static final Set<Integer> ALERTED_IDS = new HashSet<>();
    private static String bannerText = "";
    private static int bannerRgb = 0xFF80DF;
    private static int bannerEntityId = -1;
    private static int scanTicks = 0;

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
        s = s.replaceAll("[^A-Za-z0-9 '\-]", " ").replaceAll("\\s+", " ").trim();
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

    private static void triggerAlert(Minecraft mc, int entityId, String mobName, int rgb) {
        bannerEntityId = entityId;
        bannerText = "§e§l⚠ §f" + mobName + " §aNearby!";
        bannerRgb = rgb;
        if (mc.player != null) mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f, 1.15f);
    }

    public static void tick(Minecraft mc) {
        if (!MobTrackConfig.enabled || mc.level == null || mc.player == null) { ACTIVE.clear(); return; }
        if (++scanTicks < 2) return;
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
            String rawTag = as.getCustomName().getString();
            MobTrackConfig.TrackedMob hit = matchTracked(rawTag, tracked);
            if (hit == null) continue;
            String displayMob = cleanMobTag(rawTag);
            if (displayMob.isEmpty()) displayMob = hit.name;

            LivingEntity best = null;
            double bestDist = 6.5;
            for (LivingEntity le : livings) {
                double dx = le.getX() - as.getX(), dz = le.getZ() - as.getZ(), dy = as.getY() - le.getY();
                if (dy >= -1.2 && dy <= 6.5) {
                    double d = Math.hypot(dx, dz);
                    if (d < bestDist) { bestDist = d; best = le; }
                }
            }

            if (best != null) {
                if (seen.add(best.getId())) {
                    next.add(new MatchedEntity(best.getId(), false, displayMob, hit.rgb(), hit.boxGlow, hit.tracer));
                }
                if (hit.alert && ALERTED_IDS.add(as.getId())) triggerAlert(mc, best.getId(), displayMob, hit.rgb());
            } else if (seen.add(as.getId())) {
                next.add(new MatchedEntity(as.getId(), true, displayMob, hit.rgb(), hit.boxGlow, hit.tracer));
                if (hit.alert && ALERTED_IDS.add(as.getId())) triggerAlert(mc, as.getId(), displayMob, hit.rgb());
            }
        }

        for (LivingEntity le : livings) {
            if (seen.contains(le.getId())) continue;
            String name = le.hasCustomName() ? le.getCustomName().getString() : le.getType().getDescription().getString();
            MobTrackConfig.TrackedMob hit = matchTracked(name, tracked);
            if (hit != null && seen.add(le.getId())) {
                next.add(new MatchedEntity(le.getId(), false, hit.name, hit.rgb(), hit.boxGlow, hit.tracer));
                if (hit.alert && ALERTED_IDS.add(le.getId())) triggerAlert(mc, le.getId(), hit.name, hit.rgb());
            }
        }

        ACTIVE.clear();
        ACTIVE.addAll(next);
    }

    public static void renderHud(GuiGraphicsExtractor g, DeltaTracker delta) {
        if (!MobTrackConfig.enabled || bannerText.isEmpty() || bannerEntityId == -1) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { bannerText = ""; bannerEntityId = -1; return; }
        Entity trackedEnt = mc.level.getEntity(bannerEntityId);
        if (trackedEnt == null || !trackedEnt.isAlive()) { bannerText = ""; bannerEntityId = -1; return; }
        int tw = mc.font.width(bannerText) + 16;
        g.pose().pushMatrix();
        g.pose().translate((float) DianaConfig.alertHudX, (float) DianaConfig.alertHudY);
        g.pose().scale(DianaConfig.alertHudScale, DianaConfig.alertHudScale);
        g.fill(0, 0, tw, 18, 0xCC0D1017);
        g.fill(0, 0, 2, 18, 0xFF000000 | bannerRgb);
        g.centeredText(mc.font, bannerText, tw / 2, 5, 0xFFFFFFFF);
        g.pose().popMatrix();
    }

    public static void render(LevelRenderContext ctx) {
        if (!MobTrackConfig.enabled || ACTIVE.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        for (MatchedEntity m : ACTIVE) {
            Entity e = mc.level.getEntity(m.entityId);
            if (e == null || !e.isAlive()) continue;
            AABB box = m.isTagFallback
                ? new AABB(e.getX() - 0.55, e.getY() - 1.8, e.getZ() - 0.55, e.getX() + 0.55, e.getY() - 0.1, e.getZ() + 0.55)
                : e.getBoundingBox().inflate(0.08);
            if (m.boxGlow) DianaRender3D.drawHitbox(ctx, box, m.rgb, 2.5f);
            if (m.tracer) DianaRender3D.drawLineFromCrosshair(ctx, box.getCenter(), m.rgb, 2.0f);
        }
    }
}
