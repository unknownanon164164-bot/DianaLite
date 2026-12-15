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

    public static void refreshIfNeeded() {
        long now = System.currentTimeMillis();
        if (fetching || now - lastFetch < 300_000L) return;
        fetching = true;
        CompletableFuture.runAsync(() -> {
            try {
                HttpClient client = HttpClient.newBuilder()
                        .followRedirects(HttpClient.Redirect.NORMAL)
                        .connectTimeout(Duration.ofSeconds(8))
                        .build();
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
            HttpRequest req = HttpRequest.newBuilder(URI.create("https://" + "api.hypixel.net/v2/skyblock/bazaar"))
                    .header("User-Agent", "DianaLite")
                    .timeout(Duration.ofSeconds(10))
                    .GET().build();
            String body = client.send(req, HttpResponse.BodyHandlers.ofString()).body();
            extractBz(body, "ENCHANTMENT_ULTIMATE_CHIMERA_1", "chim");
            extractBz(body, "ENCHANTMENT_LOOTING_7", "book");
            extractBz(body, "ENCHANTMENT_LOOTING_NEW_7", "book");
            extractBz(body, "GRIFFIN_FEATHER", "feather");
            extractBz(body, "BRAIDED_GRIFFIN_FEATHER", "braided");
            extractBz(body, "MYTHOS_FRAGMENT", "fragment");
            extractBz(body, "ANCIENT_CLAW", "claw");
            extractBz(body, "DAEDALUS_STICK", "stick");
            extractBz(body, "MINOS_RELIC", "relic");
            extractBz(body, "MANTI_CORE", "core");
            extractBz(body, "SHIMMERING_WOOL", "wool");
            extractBz(body, "FATED_STINGER", "stinger");
            extractBz(body, "FATEFUL_STINGER", "stinger");
            extractBz(body, "BRAIN_FOOD", "brain");
            extractBz(body, "DWARF_TURTLE_SHELMET", "shelmet");
            extractBz(body, "CROCHET_TIGER_PLUSHIE", "plushie");
            extractBz(body, "ANTIQUE_REMEDIES", "remedy");
            extractBz(body, "WASHED_UP_SOUVENIR", "souvenir");
            extractBz(body, "CRETAN_URN", "urn");
            extractBz(body, "HILT_OF_REVELATIONS", "hilt");
        } catch (Exception ignored) {}
    }

    private static void extractBz(String json, String id, String key) {
        int idx = json.indexOf("\"" + id + "\"");
        if (idx < 0) return;
        int qs = json.indexOf("\"quick_status\"", idx);
        if (qs < 0 || qs - idx > 15000) return;
        Matcher m = Pattern.compile("\"sellPrice\"\\s*:\\s*([0-9.E+-]+)").matcher(json.substring(qs, Math.min(json.length(), qs + 400)));
        if (m.find()) {
            double val = Double.parseDouble(m.group(1));
            if (val > 0) PRICES.put(key, val);
        }
    }

    private static void fetchLowestBin(HttpClient client) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create("https://" + "moulberry.codes/lowestbin.json"))
                    .header("User-Agent", "DianaLite")
                    .timeout(Duration.ofSeconds(10))
                    .GET().build();
            String body = client.send(req, HttpResponse.BodyHandlers.ofString()).body();
            extractBinIfMissing(body, "DAEDALUS_STICK", "stick");
            extractBinIfMissing(body, "MINOS_RELIC", "relic");
            extractBinIfMissing(body, "DWARF_TURTLE_SHELMET", "shelmet");
            extractBinIfMissing(body, "CROCHET_TIGER_PLUSHIE", "plushie");
            extractBinIfMissing(body, "ANTIQUE_REMEDIES", "remedy");
            extractBinIfMissing(body, "CROWN_OF_GREED", "crown");
            extractBinIfMissing(body, "WASHED_UP_SOUVENIR", "souvenir");
            extractBinIfMissing(body, "CRETAN_URN", "urn");
            extractBinIfMissing(body, "HILT_OF_REVELATIONS", "hilt");
            extractBinIfMissing(body, "MYTH_THE_FISH", "myth");
            extractBinIfMissing(body, "DYE_MYTHOLOGICAL", "dye");
        } catch (Exception ignored) {}
    }

    private static void extractBinIfMissing(String json, String id, String key) {
        if (PRICES.containsKey(key)) return;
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
