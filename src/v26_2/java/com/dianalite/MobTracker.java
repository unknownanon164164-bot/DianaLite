package com.dianalite;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.*;

public class MobTracker {
    public record MatchedEntity(int entityId, String matchedName, int rgb, boolean boxGlow, boolean tracer) {}
    private static final List<MatchedEntity> ACTIVE = new ArrayList<>();
    private static final Set<Integer> GLOW_IDS = new HashSet<>();
    private static int scanTicks = 0;

    public static boolean shouldGlow(Entity e) { return MobTrackConfig.enabled && GLOW_IDS.contains(e.getId()); }
    public static int getGlowColor(Entity e) {
        for (MatchedEntity m : ACTIVE) if (m.entityId == e.getId() && m.boxGlow) return m.rgb;
        return -1;
    }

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

    public static void tick(Minecraft mc) {
        if (!MobTrackConfig.enabled || mc.level == null || mc.player == null) { ACTIVE.clear(); GLOW_IDS.clear(); return; }
        if (++scanTicks < 4) return;
        scanTicks = 0;

        List<MobTrackConfig.TrackedMob> tracked = MobTrackConfig.getActiveList();
        if (tracked.isEmpty()) { ACTIVE.clear(); GLOW_IDS.clear(); return; }

        List<LivingEntity> livings = new ArrayList<>();
        List<ArmorStand> tags = new ArrayList<>();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player) continue;
            if (e instanceof ArmorStand as) { if (as.hasCustomName()) tags.add(as); }
            else if (e instanceof LivingEntity le && le.isAlive()) livings.add(le);
        }

        List<MatchedEntity> next = new ArrayList<>();
        Set<Integer> nextGlow = new HashSet<>();
        Set<Integer> seen = new HashSet<>();

        for (ArmorStand as : tags) {
            String tagLower = as.getCustomName().getString().replaceAll("§.", "").toLowerCase(Locale.ROOT);
            MobTrackConfig.TrackedMob hit = null;
            for (MobTrackConfig.TrackedMob tm : tracked) {
                if ((tm.boxGlow || tm.tracer) && tagLower.contains(tm.name.toLowerCase(Locale.ROOT))) { hit = tm; break; }
            }
            if (hit == null) continue;

            LivingEntity best = null;
            double bestDist = 4.5;
            for (LivingEntity le : livings) {
                double dx = le.getX() - as.getX(), dz = le.getZ() - as.getZ(), dy = as.getY() - le.getY();
                if (dy >= -0.5 && dy <= 3.8) {
                    double d = Math.hypot(dx, dz);
                    if (d < bestDist) { bestDist = d; best = le; }
                }
            }
            if (best != null && seen.add(best.getId())) {
                next.add(new MatchedEntity(best.getId(), hit.name, hit.rgb(), hit.boxGlow, hit.tracer));
                if (hit.boxGlow) nextGlow.add(best.getId());
            }
        }
        ACTIVE.clear(); ACTIVE.addAll(next);
        GLOW_IDS.clear(); GLOW_IDS.addAll(nextGlow);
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
