package com.dianalite;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PriceTracker {
    private static final Map<String, Double> PRICES = new ConcurrentHashMap<>();
    private static volatile long lastFetch = 0L;
    private static volatile boolean fetching = false;

    static {
        PRICES.put("chim", 125_000_000.0);
        PRICES.put("book", 45_000_000.0);
        PRICES.put("stick", 13_000_000.0);
        PRICES.put("relic", 18_000_000.0);
        PRICES.put("core", 8_000_000.0);
        PRICES.put("wool", 5_000_000.0);
        PRICES.put("stinger", 3_000_000.0);
        PRICES.put("brain", 1_500_000.0);
        PRICES.put("dye", 250_000_000.0);
        PRICES.put("feather", 220_000.0);
        PRICES.put("claw", 25_000.0);
        PRICES.put("shelmet", 1_200_000.0);
        PRICES.put("plushie", 1_000_000.0);
        PRICES.put("remedy", 600_000.0);
        PRICES.put("crown", 4_500_000.0);
        PRICES.put("souvenir", 3_000_000.0);
        PRICES.put("urn", 2_000_000.0);
        PRICES.put("hilt", 2_500_000.0);
        PRICES.put("myth", 5_000_000.0);
    }

    public static void refreshIfNeeded() {
        long now = System.currentTimeMillis();
        if (fetching || now - lastFetch < 600_000L) return;
        fetching = true;
        CompletableFuture.runAsync(() -> {
            try {
                HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).build();
                fetchBazaar(client);
                fetchLowestBin(client);
                lastFetch = System.currentTimeMillis();
            } catch (Exception ignored) {
            } finally {
                fetching = false;
            }
        });
    }

    private static void fetchBazaar(HttpClient client) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create("https://" + "api.hypixel.net/v2/skyblock/bazaar")).timeout(Duration.ofSeconds(8)).GET().build();
            String body = client.send(req, HttpResponse.BodyHandlers.ofString()).body();
            extractBz(body, "ENCHANTMENT_ULTIMATE_CHIMERA_1", "chim");
            extractBz(body, "ENCHANTMENT_LOOTING_7", "book");
            extractBz(body, "ENCHANTMENT_LOOTING_NEW_7", "book");
            extractBz(body, "GRIFFIN_FEATHER", "feather");
            extractBz(body, "ANCIENT_CLAW", "claw");
            extractBz(body, "MANTI_CORE", "core");
            extractBz(body, "SHIMMERING_WOOL", "wool");
            extractBz(body, "FATED_STINGER", "stinger");
            extractBz(body, "BRAIN_FOOD", "brain");
            extractBz(body, "DAEDALUS_STICK", "stick");
        } catch (Exception ignored) {}
    }

    private static void extractBz(String json, String id, String key) {
        int idx = json.indexOf("\"" + id + "\"");
        if (idx < 0) return;
        int qs = json.indexOf("\"quick_status\"", idx);
        if (qs < 0 || qs - idx > 12000) return;
        Matcher m = Pattern.compile("\"sellPrice\"\\s*:\\s*([0-9.E+-]+)").matcher(json.substring(qs, Math.min(json.length(), qs + 400)));
        if (m.find()) {
            double val = Double.parseDouble(m.group(1));
            if (val > 0) PRICES.put(key, val);
        }
    }

    private static void fetchLowestBin(HttpClient client) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create("https://" + "moulberry.codes/lowestbin.json")).timeout(Duration.ofSeconds(8)).GET().build();
            String body = client.send(req, HttpResponse.BodyHandlers.ofString()).body();
            extractBin(body, "DAEDALUS_STICK", "stick");
            extractBin(body, "MINOS_RELIC", "relic");
            extractBin(body, "DWARF_TURTLE_SHELMET", "shelmet");
            extractBin(body, "CROCHET_TIGER_PLUSHIE", "plushie");
            extractBin(body, "ANTIQUE_REMEDIES", "remedy");
            extractBin(body, "CROWN_OF_GREED", "crown");
            extractBin(body, "WASHED_UP_SOUVENIR", "souvenir");
            extractBin(body, "CRETAN_URN", "urn");
            extractBin(body, "HILT_OF_REVELATIONS", "hilt");
            extractBin(body, "MYTH_THE_FISH", "myth");
            extractBin(body, "DYE_MYTHOLOGICAL", "dye");
        } catch (Exception ignored) {}
    }

    private static void extractBin(String json, String id, String key) {
        Matcher m = Pattern.compile("\"" + id + "\"\\s*:\\s*([0-9.E+-]+)").matcher(json);
        if (m.find()) {
            double val = Double.parseDouble(m.group(1));
            if (val > 0) PRICES.put(key, val);
        }
    }

    public static double get(String key) { return PRICES.getOrDefault(key, 0.0); }

    public static String formatCoins(double coins) {
        if (coins >= 1_000_000_000.0) return String.format("%.2fB", coins / 1_000_000_000.0);
        if (coins >= 1_000_000.0) return String.format("%.1fM", coins / 1_000_000.0);
        if (coins >= 1_000.0) return String.format("%.1fK", coins / 1_000.0);
        return String.format("%.0f", coins);
    }
}
