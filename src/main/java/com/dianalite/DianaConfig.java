package com.dianalite;

import net.fabricmc.loader.api.FabricLoader;
import java.io.*;
import java.nio.file.Path;
import java.util.Properties;

public class DianaConfig {
    public static boolean burrowGuesser = true;
    public static boolean guessNextBurrow = true;
    public static boolean multiGuesses = false;
    public static boolean guessFromArrow = true;
    public static boolean showNearbyBurrows = true;
    public static boolean guessTracerLine = true;
    public static boolean optimalOrderLines = true;
    public static boolean subGuesses = true;
    public static boolean chainStepColor = true;
    public static boolean useSpadeTitles = true;
    public static boolean spadeOptimizer = true;
    public static boolean groupNearbyWarps = true;
    public static boolean persistChains = true;
    public static boolean chatWaypoints = true;
    public static boolean rareMobWaypoints = true;
    public static boolean elusiveMobHitbox = true;
    public static boolean hidePlayersNearRareMobs = true;
    public static int killTimeMode = 1;
    public static int cocoonAlertMode = 2;
    public static boolean lootshareMessage = true;
    public static boolean lootshareOverlay = true;
    public static boolean profitOverlay = true;
    public static boolean sphinxSolver = true;
    public static boolean hideonfloorHighlight = true;
    public static boolean duplicoFinder = true;
    public static boolean sparklingCritterAlert = true;
    public static boolean safariDropHighlight = true;
    public static boolean hideyhoFinder = true;
    public static boolean hideonwallHighlight = true;
    public static boolean bloodbatHighlight = true;
    public static boolean dropAnnouncer = true;
    public static boolean partyCommands = true;

    public static boolean pcManagement = true;
    public static boolean pcStats = true;
    public static boolean pcMobs = true;
    public static boolean pcDrops = true;
    public static boolean pcSince = true;
    public static boolean pcUtility = true;

    public static boolean announceChimera = true;
    public static boolean announceLooting7 = true;
    public static boolean announceDaedalusStick = true;
    public static boolean announceMinosRelic = true;
    public static boolean announceManticore = true;
    public static boolean announceFatedStinger = true;
    public static boolean announceShimmeringWool = true;
    public static boolean announceBrainFood = true;
    public static boolean announceMythologicalDye = true;
    public static boolean announceShelmet = false;
    public static boolean announcePlushie = false;
    public static boolean announceRemedies = false;
    public static boolean announceCrownOfGreed = false;
    public static boolean announceSouvenir = false;
    public static boolean announceCretanUrn = false;
    public static boolean announceHilt = false;
    public static boolean announceMythTheFish = false;

    public static boolean warpHub = true;
    public static boolean warpCastle = true;
    public static boolean warpMuseum = true;
    public static boolean warpWizard = true;
    public static boolean warpCrypt = true;
    public static boolean warpDa = true;
    public static boolean warpStonks = true;
    public static boolean warpCarnival = true;
    public static boolean warpTaylor = true;
    public static boolean warpBazaar = true;

    public static int hudX = 10;
    public static int hudY = 40;
    public static int lsHudX = 175;
    public static int lsHudY = 40;

    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("dianalite.properties");

    public static void load() {
        File file = CONFIG_PATH.toFile();
        if (!file.exists()) { save(); return; }
        try (InputStream in = new FileInputStream(file)) {
            Properties p = new Properties();
            p.load(in);
            burrowGuesser = Boolean.parseBoolean(p.getProperty("burrowGuesser", "true"));
            guessNextBurrow = Boolean.parseBoolean(p.getProperty("guessNextBurrow", "true"));
            multiGuesses = Boolean.parseBoolean(p.getProperty("multiGuesses", "false"));
            guessFromArrow = Boolean.parseBoolean(p.getProperty("guessFromArrow", "true"));
            showNearbyBurrows = Boolean.parseBoolean(p.getProperty("showNearbyBurrows", "true"));
            guessTracerLine = Boolean.parseBoolean(p.getProperty("guessTracerLine", "true"));
            optimalOrderLines = Boolean.parseBoolean(p.getProperty("optimalOrderLines", "true"));
            subGuesses = Boolean.parseBoolean(p.getProperty("subGuesses", "true"));
            chainStepColor = Boolean.parseBoolean(p.getProperty("chainStepColor", "true"));
            useSpadeTitles = Boolean.parseBoolean(p.getProperty("useSpadeTitles", "true"));
            spadeOptimizer = Boolean.parseBoolean(p.getProperty("spadeOptimizer", "true"));
            groupNearbyWarps = Boolean.parseBoolean(p.getProperty("groupNearbyWarps", "true"));
            persistChains = Boolean.parseBoolean(p.getProperty("persistChains", "true"));
            chatWaypoints = Boolean.parseBoolean(p.getProperty("chatWaypoints", "true"));
            warpHub = Boolean.parseBoolean(p.getProperty("warpHub", "true"));
            warpCastle = Boolean.parseBoolean(p.getProperty("warpCastle", "true"));
            warpMuseum = Boolean.parseBoolean(p.getProperty("warpMuseum", "true"));
            warpWizard = Boolean.parseBoolean(p.getProperty("warpWizard", "true"));
            warpCrypt = Boolean.parseBoolean(p.getProperty("warpCrypt", "true"));
            warpDa = Boolean.parseBoolean(p.getProperty("warpDa", "true"));
            warpStonks = Boolean.parseBoolean(p.getProperty("warpStonks", "true"));
            warpCarnival = Boolean.parseBoolean(p.getProperty("warpCarnival", "true"));
            warpTaylor = Boolean.parseBoolean(p.getProperty("warpTaylor", "true"));
            warpBazaar = Boolean.parseBoolean(p.getProperty("warpBazaar", "true"));
            rareMobWaypoints = Boolean.parseBoolean(p.getProperty("rareMobWaypoints", "true"));
            elusiveMobHitbox = Boolean.parseBoolean(p.getProperty("elusiveMobHitbox", "true"));
            hidePlayersNearRareMobs = Boolean.parseBoolean(p.getProperty("hidePlayersNearRareMobs", "true"));
            killTimeMode = Integer.parseInt(p.getProperty("killTimeMode", "1"));
            cocoonAlertMode = Integer.parseInt(p.getProperty("cocoonAlertMode", "2"));
            lootshareMessage = Boolean.parseBoolean(p.getProperty("lootshareMessage", "true"));
            lootshareOverlay = Boolean.parseBoolean(p.getProperty("lootshareOverlay", "true"));
            profitOverlay = Boolean.parseBoolean(p.getProperty("profitOverlay", "true"));
            sphinxSolver = Boolean.parseBoolean(p.getProperty("sphinxSolver", "true"));
            hideonfloorHighlight = Boolean.parseBoolean(p.getProperty("hideonfloorHighlight", "true"));
            duplicoFinder = Boolean.parseBoolean(p.getProperty("duplicoFinder", "true"));
            sparklingCritterAlert = Boolean.parseBoolean(p.getProperty("sparklingCritterAlert", "true"));
            safariDropHighlight = Boolean.parseBoolean(p.getProperty("safariDropHighlight", "true"));
            hideyhoFinder = Boolean.parseBoolean(p.getProperty("hideyhoFinder", "true"));
            hideonwallHighlight = Boolean.parseBoolean(p.getProperty("hideonwallHighlight", "true"));
            bloodbatHighlight = Boolean.parseBoolean(p.getProperty("bloodbatHighlight", "true"));
            dropAnnouncer = Boolean.parseBoolean(p.getProperty("dropAnnouncer", "true"));
            partyCommands = Boolean.parseBoolean(p.getProperty("partyCommands", "true"));

            pcManagement = Boolean.parseBoolean(p.getProperty("pcManagement", "true"));
            pcStats = Boolean.parseBoolean(p.getProperty("pcStats", "true"));
            pcMobs = Boolean.parseBoolean(p.getProperty("pcMobs", "true"));
            pcDrops = Boolean.parseBoolean(p.getProperty("pcDrops", "true"));
            pcSince = Boolean.parseBoolean(p.getProperty("pcSince", "true"));
            pcUtility = Boolean.parseBoolean(p.getProperty("pcUtility", "true"));

            announceChimera = Boolean.parseBoolean(p.getProperty("announceChimera", "true"));
            announceLooting7 = Boolean.parseBoolean(p.getProperty("announceLooting7", "true"));
            announceDaedalusStick = Boolean.parseBoolean(p.getProperty("announceDaedalusStick", "true"));
            announceMinosRelic = Boolean.parseBoolean(p.getProperty("announceMinosRelic", "true"));
            announceManticore = Boolean.parseBoolean(p.getProperty("announceManticore", "true"));
            announceFatedStinger = Boolean.parseBoolean(p.getProperty("announceFatedStinger", "true"));
            announceShimmeringWool = Boolean.parseBoolean(p.getProperty("announceShimmeringWool", "true"));
            announceBrainFood = Boolean.parseBoolean(p.getProperty("announceBrainFood", "true"));
            announceMythologicalDye = Boolean.parseBoolean(p.getProperty("announceMythologicalDye", "true"));
            announceShelmet = Boolean.parseBoolean(p.getProperty("announceShelmet", "false"));
            announcePlushie = Boolean.parseBoolean(p.getProperty("announcePlushie", "false"));
            announceRemedies = Boolean.parseBoolean(p.getProperty("announceRemedies", "false"));
            announceCrownOfGreed = Boolean.parseBoolean(p.getProperty("announceCrownOfGreed", "false"));
            announceSouvenir = Boolean.parseBoolean(p.getProperty("announceSouvenir", "false"));
            announceCretanUrn = Boolean.parseBoolean(p.getProperty("announceCretanUrn", "false"));
            announceHilt = Boolean.parseBoolean(p.getProperty("announceHilt", "false"));
            announceMythTheFish = Boolean.parseBoolean(p.getProperty("announceMythTheFish", "false"));

            hudX = Integer.parseInt(p.getProperty("hudX", "10"));
            hudY = Integer.parseInt(p.getProperty("hudY", "40"));
            lsHudX = Integer.parseInt(p.getProperty("lsHudX", "175"));
            lsHudY = Integer.parseInt(p.getProperty("lsHudY", "40"));
        } catch (Exception ignored) {}
    }

    public static void save() {
        try (OutputStream out = new FileOutputStream(CONFIG_PATH.toFile())) {
            Properties p = new Properties();
            p.setProperty("burrowGuesser", String.valueOf(burrowGuesser));
            p.setProperty("guessNextBurrow", String.valueOf(guessNextBurrow));
            p.setProperty("multiGuesses", String.valueOf(multiGuesses));
            p.setProperty("guessFromArrow", String.valueOf(guessFromArrow));
            p.setProperty("showNearbyBurrows", String.valueOf(showNearbyBurrows));
            p.setProperty("guessTracerLine", String.valueOf(guessTracerLine));
            p.setProperty("optimalOrderLines", String.valueOf(optimalOrderLines));
            p.setProperty("subGuesses", String.valueOf(subGuesses));
            p.setProperty("chainStepColor", String.valueOf(chainStepColor));
            p.setProperty("useSpadeTitles", String.valueOf(useSpadeTitles));
            p.setProperty("spadeOptimizer", String.valueOf(spadeOptimizer));
            p.setProperty("groupNearbyWarps", String.valueOf(groupNearbyWarps));
            p.setProperty("persistChains", String.valueOf(persistChains));
            p.setProperty("chatWaypoints", String.valueOf(chatWaypoints));
            p.setProperty("warpHub", String.valueOf(warpHub));
            p.setProperty("warpCastle", String.valueOf(warpCastle));
            p.setProperty("warpMuseum", String.valueOf(warpMuseum));
            p.setProperty("warpWizard", String.valueOf(warpWizard));
            p.setProperty("warpCrypt", String.valueOf(warpCrypt));
            p.setProperty("warpDa", String.valueOf(warpDa));
            p.setProperty("warpStonks", String.valueOf(warpStonks));
            p.setProperty("warpCarnival", String.valueOf(warpCarnival));
            p.setProperty("warpTaylor", String.valueOf(warpTaylor));
            p.setProperty("warpBazaar", String.valueOf(warpBazaar));
            p.setProperty("rareMobWaypoints", String.valueOf(rareMobWaypoints));
            p.setProperty("elusiveMobHitbox", String.valueOf(elusiveMobHitbox));
            p.setProperty("hidePlayersNearRareMobs", String.valueOf(hidePlayersNearRareMobs));
            p.setProperty("killTimeMode", String.valueOf(killTimeMode));
            p.setProperty("cocoonAlertMode", String.valueOf(cocoonAlertMode));
            p.setProperty("lootshareMessage", String.valueOf(lootshareMessage));
            p.setProperty("lootshareOverlay", String.valueOf(lootshareOverlay));
            p.setProperty("profitOverlay", String.valueOf(profitOverlay));
            p.setProperty("sphinxSolver", String.valueOf(sphinxSolver));
            p.setProperty("hideonfloorHighlight", String.valueOf(hideonfloorHighlight));
            p.setProperty("duplicoFinder", String.valueOf(duplicoFinder));
            p.setProperty("sparklingCritterAlert", String.valueOf(sparklingCritterAlert));
            p.setProperty("safariDropHighlight", String.valueOf(safariDropHighlight));
            p.setProperty("hideyhoFinder", String.valueOf(hideyhoFinder));
            p.setProperty("hideonwallHighlight", String.valueOf(hideonwallHighlight));
            p.setProperty("bloodbatHighlight", String.valueOf(bloodbatHighlight));
            p.setProperty("dropAnnouncer", String.valueOf(dropAnnouncer));
            p.setProperty("partyCommands", String.valueOf(partyCommands));

            p.setProperty("pcManagement", String.valueOf(pcManagement));
            p.setProperty("pcStats", String.valueOf(pcStats));
            p.setProperty("pcMobs", String.valueOf(pcMobs));
            p.setProperty("pcDrops", String.valueOf(pcDrops));
            p.setProperty("pcSince", String.valueOf(pcSince));
            p.setProperty("pcUtility", String.valueOf(pcUtility));

            p.setProperty("announceChimera", String.valueOf(announceChimera));
        p.setProperty("announceLooting7", String.valueOf(announceLooting7));
            p.setProperty("announceDaedalusStick", String.valueOf(announceDaedalusStick));
            p.setProperty("announceMinosRelic", String.valueOf(announceMinosRelic));
            p.setProperty("announceManticore", String.valueOf(announceManticore));
            p.setProperty("announceFatedStinger", String.valueOf(announceFatedStinger));
            p.setProperty("announceShimmeringWool", String.valueOf(announceShimmeringWool));
            p.setProperty("announceBrainFood", String.valueOf(announceBrainFood));
            p.setProperty("announceMythologicalDye", String.valueOf(announceMythologicalDye));
            p.setProperty("announceShelmet", String.valueOf(announceShelmet));
            p.setProperty("announcePlushie", String.valueOf(announcePlushie));
            p.setProperty("announceRemedies", String.valueOf(announceRemedies));
            p.setProperty("announceCrownOfGreed", String.valueOf(announceCrownOfGreed));
            p.setProperty("announceSouvenir", String.valueOf(announceSouvenir));
            p.setProperty("announceCretanUrn", String.valueOf(announceCretanUrn));
            p.setProperty("announceHilt", String.valueOf(announceHilt));
            p.setProperty("announceMythTheFish", String.valueOf(announceMythTheFish));

            p.setProperty("hudX", String.valueOf(hudX));
            p.setProperty("hudY", String.valueOf(hudY));
            p.setProperty("lsHudX", String.valueOf(lsHudX));
            p.setProperty("lsHudY", String.valueOf(lsHudY));
            p.store(out, "DianaLite Settings");
        } catch (Exception ignored) {}
    }
}
