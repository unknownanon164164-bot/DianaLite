package com.dianalite;

import net.fabricmc.loader.api.FabricLoader;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class MobTrackConfig {
    public static final int[] PALETTE = { 0xFF80DF, 0x55FFFF, 0xFFAA00, 0x55FF55, 0xFF5555, 0xFFFFFF };
    public static final String[] PALETTE_NAMES = { "§dPink", "§bCyan", "§6Gold", "§aGreen", "§cRed", "§fWhite" };

    public static class TrackedMob {
        public final String name;
        public boolean boxGlow;
        public boolean tracer;
        public boolean alert;
        public int colorIdx;

        public TrackedMob(String name, boolean boxGlow, boolean tracer, boolean alert, int colorIdx) {
            this.name = name;
            this.boxGlow = boxGlow;
            this.tracer = tracer;
            this.alert = alert;
            this.colorIdx = Math.floorMod(colorIdx, PALETTE.length);
        }

        public int rgb() { return PALETTE[Math.floorMod(colorIdx, PALETTE.length)]; }
    }

    public static final Map<String, List<TrackedMob>> PROFILES = new LinkedHashMap<>();
    public static String activeProfile = "Diana";
    public static boolean enabled = true;
    private static List<String> ALL_MOBS = null;

    public static List<String> getAllMobs() {
        if (ALL_MOBS != null) return ALL_MOBS;
        List<String> loaded = new ArrayList<>();
        try (InputStream is = MobTrackConfig.class.getResourceAsStream("/assets/dianalite/mobs.txt")) {
            if (is != null) {
                for (String line : new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8)).lines().toList()) {
                    String t = line.trim();
                    if (!t.isEmpty()) loaded.add(t);
                }
            }
        } catch (Exception ignored) {}
        ALL_MOBS = loaded;
        return ALL_MOBS;
    }

    public static List<TrackedMob> getActiveList() {
        if (PROFILES.isEmpty()) initDefaults();
        return PROFILES.computeIfAbsent(activeProfile, k -> new ArrayList<>());
    }

    private static void initDefaults() {
        PROFILES.clear();
        List<TrackedMob> diana = new ArrayList<>();
        diana.add(new TrackedMob("Minos Inquisitor", true, true, true, 0));
        diana.add(new TrackedMob("Manticore", true, true, true, 2));
        diana.add(new TrackedMob("King Minos", true, true, true, 4));
        PROFILES.put("Diana", diana);
        List<TrackedMob> slayers = new ArrayList<>();
        slayers.add(new TrackedMob("Voidgloom Seraph", true, true, false, 0));
        slayers.add(new TrackedMob("Inferno Demonlord", true, true, false, 4));
        PROFILES.put("Slayers", slayers);
        activeProfile = "Diana";
    }

    public static void load() {
        PROFILES.clear();
        Path file = FabricLoader.getInstance().getConfigDir().resolve("dianalite_mob_profiles.properties");
        if (!Files.exists(file)) { initDefaults(); save(); return; }
        try (InputStream in = Files.newInputStream(file)) {
            Properties p = new Properties();
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            enabled = Boolean.parseBoolean(p.getProperty("enabled", "true"));
            activeProfile = p.getProperty("activeProfile", "Diana");
            String profNames = p.getProperty("profiles", "");
            for (String pn : profNames.split("\\|")) {
                if (pn.isBlank()) continue;
                List<TrackedMob> list = new ArrayList<>();
                String raw = p.getProperty("p." + pn, "");
                for (String entry : raw.split(";")) {
                    String[] parts = entry.split(",");
                    if (parts.length >= 5 && !parts[0].isBlank()) {
                        list.add(new TrackedMob(parts[0], "1".equals(parts[1]), "1".equals(parts[2]), "1".equals(parts[3]), parseInt(parts[4])));
                    } else if (parts.length >= 4 && !parts[0].isBlank()) {
                        list.add(new TrackedMob(parts[0], "1".equals(parts[1]), "1".equals(parts[2]), false, parseInt(parts[3])));
                    }
                }
                PROFILES.put(pn, list);
            }
            if (PROFILES.isEmpty()) initDefaults();
            if (!PROFILES.containsKey(activeProfile)) activeProfile = PROFILES.keySet().iterator().next();
        } catch (Exception e) { initDefaults(); }
    }

    public static void save() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("dianalite_mob_profiles.properties");
        try (OutputStream out = Files.newOutputStream(file)) {
            Properties p = new Properties();
            p.setProperty("enabled", String.valueOf(enabled));
            p.setProperty("activeProfile", activeProfile);
            p.setProperty("profiles", String.join("|", PROFILES.keySet()));
            for (Map.Entry<String, List<TrackedMob>> e : PROFILES.entrySet()) {
                List<String> serialized = new ArrayList<>();
                for (TrackedMob m : e.getValue()) {
                    serialized.add(m.name.replace(";", "").replace(",", "") + "," + (m.boxGlow ? "1" : "0") + "," + (m.tracer ? "1" : "0") + "," + (m.alert ? "1" : "0") + "," + m.colorIdx);
                }
                p.setProperty("p." + e.getKey(), String.join(";", serialized));
            }
            p.store(out, "DianaLite Mob Tracker Profiles");
        } catch (Exception ignored) {}
    }

    private static int parseInt(String s) { try { return Integer.parseInt(s.trim()); } catch (Exception e) { return 0; } }
}
