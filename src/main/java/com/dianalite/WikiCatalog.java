package com.dianalite;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class WikiCatalog {
    public record ItemEntry(String id, String name, String[] sources, String[] grid, String[] usedIn, String[] lore) {}
    public record MobDrop(String itemId, int count, String chance) {}
    public record MobEntry(String id, String name, List<MobDrop> drops, String[] lore) {}

    private static boolean loaded = false;
    public static final Map<String, ItemEntry> ITEMS_BY_ID = new LinkedHashMap<>();
    public static final List<ItemEntry> ITEMS = new ArrayList<>();
    public static final List<MobEntry> MOBS = new ArrayList<>();

    public static void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        try (InputStream is = WikiCatalog.class.getResourceAsStream("/assets/dianalite/wiki_db.tsv")) {
            if (is == null) return;
            BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
            String line;
            while ((line = br.readLine()) != null) {
                String[] p = line.split("\t", -1);
                if (p.length >= 7 && "ITEM".equals(p[0])) {
                    String[] srcs = p[3].isEmpty() ? new String[0] : p[3].split(";;");
                    String[] grid = p[4].isEmpty() ? new String[0] : p[4].split(",", -1);
                    String[] uses = p[5].isEmpty() ? new String[0] : p[5].split(",");
                    String[] lore = p[6].isEmpty() ? new String[0] : p[6].split(" \\| ");
                    ItemEntry ie = new ItemEntry(p[1], p[2], srcs, grid, uses, lore);
                    ITEMS_BY_ID.put(p[1], ie);
                    ITEMS.add(ie);
                } else if (p.length >= 5 && "MOB".equals(p[0])) {
                    List<MobDrop> drops = new ArrayList<>();
                    if (!p[3].isEmpty()) {
                        for (String d : p[3].split(";;")) {
                            String[] dp = d.split("\\|", -1);
                            String[] ic = dp[0].split(":");
                            int cnt = ic.length > 1 ? parseInt(ic[1], 1) : 1;
                            drops.add(new MobDrop(ic[0], cnt, dp.length > 1 ? dp[1] : ""));
                        }
                    }
                    String[] lore = p[4].isEmpty() ? new String[0] : p[4].split(" \\| ");
                    MOBS.add(new MobEntry(p[1], p[2], drops, lore));
                }
            }
        } catch (Exception ignored) {}
    }

    private static int parseInt(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
    }

    public static String resolveItemName(String id) {
        ensureLoaded();
        ItemEntry ie = ITEMS_BY_ID.get(id);
        return ie != null ? ie.name() : id.replace("_", " ");
    }

    public static List<ItemEntry> searchItems(String query) {
        ensureLoaded();
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return ITEMS;
        List<ItemEntry> starts = new ArrayList<>(), contains = new ArrayList<>();
        for (ItemEntry ie : ITEMS) {
            String l = ie.name().toLowerCase(Locale.ROOT);
            if (l.startsWith(q)) starts.add(ie);
            else if (l.contains(q)) contains.add(ie);
        }
        starts.addAll(contains);
        return starts;
    }

    public static List<MobEntry> searchMobs(String query) {
        ensureLoaded();
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return MOBS;
        List<MobEntry> starts = new ArrayList<>(), contains = new ArrayList<>();
        for (MobEntry me : MOBS) {
            String l = me.name().toLowerCase(Locale.ROOT);
            if (l.startsWith(q)) starts.add(me);
            else if (l.contains(q)) contains.add(me);
        }
        starts.addAll(contains);
        return starts;
    }
}
