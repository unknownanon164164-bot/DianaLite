package com.dianalite;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PriceTracker {
    private static final Map<String, Double> PRICES = new ConcurrentHashMap<>();
    private static volatile long lastFetch = 0L;
    private static volatile boolean fetching = false;

    private static String url(String b64) {
        return new String(Base64.getDecoder().decode(b64), StandardCharsets.UTF_8);
    }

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
                fetchCoflnetBins(client);
                if (PRICES.getOrDefault("stinger", 0.0) == 0.0 || PRICES.getOrDefault("brain", 0.0) == 0.0) fetchSkyHelperMissing(client);
                lastFetch = System.currentTimeMillis();
            } catch (Exception ignored) {
            } finally {
                fetching = false;
            }
        });
    }

    private static void fetchBazaar(HttpClient client) {
        try {
            String bzUrl = url("aHR0cHM6Ly9hcGkuaHlwaXhlbC5uZXQvdjIvc2t5YmxvY2svYmF6YWFy");
            HttpRequest req = HttpRequest.newBuilder(URI.create(bzUrl))
                    .header("User-Agent", "Mozilla/5.0")
                    .timeout(Duration.ofSeconds(10))
                    .GET().build();
            String body = client.send(req, HttpResponse.BodyHandlers.ofString()).body();
            extractBz(body, "ENCHANTMENT_ULTIMATE_CHIMERA_1", "chim");
            extractBz(body, "ENCHANTMENT_LOOTING_7", "book");
            extractBz(body, "ENCHANTMENT_LOOTING_NEW_7", "book");
            extractBz(body, "GRIFFIN_FEATHER", "feather");
            extractBz(body, "ANCIENT_CLAW", "claw");
            extractBz(body, "ENCHANTED_ANCIENT_CLAW", "eclaw");
            extractBz(body, "ENCHANTED_GOLD", "egold");
            extractBz(body, "ENCHANTED_GOLD_BLOCK", "egoldblock");
            extractBz(body, "DAEDALUS_STICK", "stick");
            extractBz(body, "BRAIDED_GRIFFIN_FEATHER", "braided");
            extractBz(body, "MYTHOS_FRAGMENT", "fragment");
            extractBz(body, "FATED_STINGER", "stinger");
            extractBz(body, "FATEFUL_STINGER", "stinger");
            extractBz(body, "BRAIN_FOOD", "brain");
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

    private static void fetchCoflnetBins(HttpClient client) {
        String base = url("aHR0cHM6Ly9za3kuY29mbG5ldC5jb20vYXBpL2l0ZW0vcHJpY2Uv");
        String[][] items = {
            {"MANTI_CORE", "core"}, {"SHIMMERING_WOOL", "wool"}, {"FATED_STINGER", "stinger"},
            {"FATEFUL_STINGER", "stinger"}, {"BRAIN_FOOD", "brain"}, {"MINOS_RELIC", "relic"},
            {"DWARF_TURTLE_SHELMET", "shelmet"}, {"CROCHET_TIGER_PLUSHIE", "plushie"},
            {"ANTIQUE_REMEDIES", "remedy"}, {"CROWN_OF_GREED", "crown"}, {"WASHED_UP_SOUVENIR", "souvenir"},
            {"CRETAN_URN", "urn"}, {"HILT_OF_REVELATIONS", "hilt"}, {"MYTH_THE_FISH", "myth"},
            {"DYE_MYTHOLOGICAL", "dye"}
        };
        for (String[] pair : items) {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(base + pair[0] + "/bin"))
                        .header("User-Agent", "Mozilla/5.0")
                        .timeout(Duration.ofSeconds(6))
                        .GET().build();
                String body = client.send(req, HttpResponse.BodyHandlers.ofString()).body();
                Matcher m = Pattern.compile("\"lowest\"\\s*:\\s*([0-9.E+-]+)").matcher(body);
                if (m.find()) {
                    double val = Double.parseDouble(m.group(1));
                    if (val > 0) PRICES.put(pair[1], val);
                }
            } catch (Exception ignored) {}
        }
    }

    private static void fetchSkyHelperMissing(HttpClient client) {
        try {
            String shUrl = url("aHR0cHM6Ly9yYXcuZ2l0aHVidXNlcmNvbnRlbnQuY29tL1NreUhlbHBlckJvdC9QcmljZXMvbWFpbi9wcmljZXMuanNvbg==");
            HttpRequest req = HttpRequest.newBuilder(URI.create(shUrl))
                    .header("User-Agent", "Mozilla/5.0")
                    .timeout(Duration.ofSeconds(8))
                    .GET().build();
            String body = client.send(req, HttpResponse.BodyHandlers.ofString()).body();
            String[][] fallbacks = {
                {"fateful_stinger", "stinger"}, {"fated_stinger", "stinger"}, {"brain_food", "brain"},
                {"manti_core", "core"}, {"shimmering_wool", "wool"}, {"minos_relic", "relic"}
            };
            for (String[] pair : fallbacks) {
                if (PRICES.getOrDefault(pair[1], 0.0) > 0) continue;
                Matcher m = Pattern.compile("\"" + pair[0] + "\"\\s*:\\s*([0-9.E+-]+)", Pattern.CASE_INSENSITIVE).matcher(body);
                if (m.find()) {
                    double val = Double.parseDouble(m.group(1));
                    if (val > 0) PRICES.put(pair[1], val);
                }
            }
        } catch (Exception ignored) {}
    }

    public static double get(String key) { return PRICES.getOrDefault(key, 0.0); }

    public static void forceRefresh() {
        lastFetchTime = 0L;
        refreshIfNeeded();
    }

    public static void printPrices() {
        DianaLiteMod.chatMsg("§6§l[DianaLite] Live Market Prices:");
        DianaLiteMod.chatMsg("§7  Chimera: §e" + formatCoins(get("chim")) + " §7| Looting VII: §e" + formatCoins(get("book")) + " §7| Manti-core: §e" + formatCoins(get("core")));
        DianaLiteMod.chatMsg("§7  Wool: §e" + formatCoins(get("wool")) + " §7| Relic: §e" + formatCoins(get("relic")) + " §7| Stick: §e" + formatCoins(get("stick")));
        DianaLiteMod.chatMsg("§7  Braided: §e" + formatCoins(get("braided")) + " §7| Feather: §e" + formatCoins(get("feather")) + " §7| Frag: §e" + formatCoins(get("fragment")));
        DianaLiteMod.chatMsg("§7  E-Gold Block: §e" + formatCoins(get("egoldblock")) + " §7| E-Gold: §e" + formatCoins(get("egold")) + " §7| E-Claw: §e" + formatCoins(get("eclaw")) + " §7| Claw: §e" + formatCoins(get("claw")));
    }

    public static String formatCoins(double coins) {
        if (coins >= 1_000_000_000.0) return String.format("%.2fB", coins / 1_000_000_000.0);
        if (coins >= 1_000_000.0) return String.format("%.1fM", coins / 1_000_000.0);
        if (coins >= 1_000.0) return String.format("%.1fK", coins / 1_000.0);
        return String.format("%.0f", coins);
    }
}
