package com.dianalite;

import net.fabricmc.loader.api.FabricLoader;
import java.io.*;
import java.nio.file.Path;
import java.util.Properties;

public class DianaConfig {
    public static boolean chatWaypoints = true;
    public static boolean rareMobWaypoints = true;
    public static boolean lootshareMessage = true;
    public static boolean lootshareOverlay = true;
    public static boolean sphinxSolver = true;
    public static boolean hideonfloorHighlight = true;
    public static boolean duplicoFinder = true;
    public static int hudX = 10;
    public static int hudY = 40;

    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("dianalite.properties");

    public static void load() {
        File file = CONFIG_PATH.toFile();
        if (!file.exists()) {
            save();
            return;
        }
        try (InputStream in = new FileInputStream(file)) {
            Properties props = new Properties();
            props.load(in);
            chatWaypoints = Boolean.parseBoolean(props.getProperty("chatWaypoints", "true"));
            rareMobWaypoints = Boolean.parseBoolean(props.getProperty("rareMobWaypoints", "true"));
            lootshareMessage = Boolean.parseBoolean(props.getProperty("lootshareMessage", "true"));
            lootshareOverlay = Boolean.parseBoolean(props.getProperty("lootshareOverlay", "true"));
            sphinxSolver = Boolean.parseBoolean(props.getProperty("sphinxSolver", "true"));
            hideonfloorHighlight = Boolean.parseBoolean(props.getProperty("hideonfloorHighlight", "true"));
            duplicoFinder = Boolean.parseBoolean(props.getProperty("duplicoFinder", "true"));
            hudX = Integer.parseInt(props.getProperty("hudX", "10"));
            hudY = Integer.parseInt(props.getProperty("hudY", "40"));
        } catch (Exception ignored) {}
    }

    public static void save() {
        try (OutputStream out = new FileOutputStream(CONFIG_PATH.toFile())) {
            Properties props = new Properties();
            props.setProperty("chatWaypoints", String.valueOf(chatWaypoints));
            props.setProperty("rareMobWaypoints", String.valueOf(rareMobWaypoints));
            props.setProperty("lootshareMessage", String.valueOf(lootshareMessage));
            props.setProperty("lootshareOverlay", String.valueOf(lootshareOverlay));
            props.setProperty("sphinxSolver", String.valueOf(sphinxSolver));
            props.setProperty("hideonfloorHighlight", String.valueOf(hideonfloorHighlight));
            props.setProperty("duplicoFinder", String.valueOf(duplicoFinder));
            props.setProperty("hudX", String.valueOf(hudX));
            props.setProperty("hudY", String.valueOf(hudY));
            props.store(out, "DianaLite Settings");
        } catch (Exception ignored) {}
    }
}
