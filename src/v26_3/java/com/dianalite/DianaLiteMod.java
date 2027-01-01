package com.dianalite;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;


public class DianaLiteMod implements ClientModInitializer {
    public static KeyMapping clearWaypointsKey;
    public static KeyMapping sphinxAnswerKey;
    public static KeyMapping lootshareKey;
    public static KeyMapping warpWaypointKey;
    public static KeyMapping openMenuKey;
    private static boolean openSettingsNextTick = false;
    private static String lastChatRaw = "";
    private static long lastChatTime = 0L;

    public static void chatMsg(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.sendSystemMessage(Component.literal(text));
    }

    private static void handleIncoming(Component message) {
        String raw = message.getString();
        if (raw.startsWith("[Sacks]")) {
            for (Component sibling : message.toFlatList()) {
                if (!sibling.getString().contains("+")) continue;
                HoverEvent he = sibling.getStyle().getHoverEvent();
                if (he instanceof HoverEvent.ShowText st) {
                    raw = raw + " " + st.value().getString().replace("\n", " ").trim();
                    break;
                }
            }
        }
        long now = System.currentTimeMillis();
        if (raw.equals(lastChatRaw) && now - lastChatTime < 120L) return;
        lastChatRaw = raw;
        lastChatTime = now;
        if (PartyCommands.isInHub()) {
            WaypointManager.onChatMessage(raw);
            SphinxSolver.onChatMessage(message, raw);
            RareDropAnnouncer.onChatMessage(raw);
        }
        PartyCommands.onChatMessage(raw);
        VoidgloomTracker.onChatMessage(raw);
        if (PartyCommands.isInHub()) {
            LootshareTracker.onChatMessage(raw);
        }
    }

    @Override
    public void onInitializeClient() {
        DianaConfig.load();
        MobTrackConfig.load();
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> { PartyCommands.saveStats(); DianaConfig.save(); });
        PartyCommands.loadStats();
        PriceTracker.refreshIfNeeded();
        openMenuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.dianalite.open_menu", com.mojang.blaze3d.platform.InputConstants.UNKNOWN.getValue(), KeyMapping.Category.MISC));
        clearWaypointsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.dianalite.clear_waypoints", com.mojang.blaze3d.platform.InputConstants.UNKNOWN.getValue(), KeyMapping.Category.MISC));
        sphinxAnswerKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.dianalite.sphinx_answer", com.mojang.blaze3d.platform.InputConstants.UNKNOWN.getValue(), KeyMapping.Category.MISC));
        lootshareKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.dianalite.lootshare", com.mojang.blaze3d.platform.InputConstants.UNKNOWN.getValue(), KeyMapping.Category.MISC));
        warpWaypointKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.dianalite.warp_waypoint", com.mojang.blaze3d.platform.InputConstants.UNKNOWN.getValue(), KeyMapping.Category.MISC));

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> { if (!overlay) handleIncoming(message); });
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, ts) -> handleIncoming(message));

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClientSide() && entity != null) LootshareTracker.onPlayerAttack(entity);
            return InteractionResult.PASS;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (openSettingsNextTick) { openSettingsNextTick = false; client.gui.setScreen(new DianaSettingsScreen()); }
            if (MobTrackScreen.openNextTick) { MobTrackScreen.openNextTick = false; client.gui.setScreen(new MobTrackScreen()); }
            if (WikiScreen.openNextTick) { WikiScreen.openNextTick = false; client.gui.setScreen(new WikiScreen()); }
            if (DianaSettingsScreen.pendingSearch != null) { String q = DianaSettingsScreen.pendingSearch; DianaSettingsScreen.pendingSearch = null; client.gui.setScreen(DianaSettingsScreen.openWithSearch(q)); }
            while (openMenuKey.consumeClick()) client.gui.setScreen(new DianaSettingsScreen());
            while (clearWaypointsKey.consumeClick()) { WaypointManager.clearAll(); chatMsg("§a[DianaLite] Cleared all waypoints."); }
            while (sphinxAnswerKey.consumeClick()) SphinxSolver.triggerAnswer(client);
            while (lootshareKey.consumeClick()) LootshareTracker.triggerManualLootshare(client);
            while (warpWaypointKey.consumeClick()) WaypointManager.warpToLatest();
            WaypointManager.tick(client);
            LootshareTracker.tick(client);
            SafariHighlighter.tick(client);
            PartyCommands.tick(client);
            VoidgloomTracker.tick(client);
            MobTracker.tick(client);
        });

        LevelRenderEvents.COLLECT_SUBMITS.register(ctx -> { WaypointManager.render(ctx); SafariHighlighter.render(ctx); LootshareTracker.renderHitboxes(ctx); MobTracker.render(ctx); });
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath("dianalite", "lootshare_hud"), LootshareTracker::renderHud);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("dianalite", "profit_hud"), PartyCommands::renderHud);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("dianalite", "waypoint_banner"), WaypointManager::renderHud);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("dianalite", "voidgloom_hud"), VoidgloomTracker::renderHud);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("dianalite", "mobtrack_banner"), MobTracker::renderHud);

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommands.literal("dianalite").executes(ctx -> { openSettingsNextTick = true; return 1; }));
            dispatcher.register(ClientCommands.literal("dl").executes(ctx -> { openSettingsNextTick = true; return 1; }));
            dispatcher.register(ClientCommands.literal("dlcraft").executes(ctx -> { WikiScreen.openNextTick = true; return 1; }).then(ClientCommands.argument("query", com.mojang.brigadier.arguments.StringArgumentType.greedyString()).executes(ctx -> { WikiScreen.setQueryAndOpen(com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "query")); return 1; })));
            dispatcher.register(ClientCommands.literal("dlwiki").executes(ctx -> { WikiScreen.openNextTick = true; return 1; }).then(ClientCommands.argument("query", com.mojang.brigadier.arguments.StringArgumentType.greedyString()).executes(ctx -> { WikiScreen.setQueryAndOpen(com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "query")); return 1; })));
            dispatcher.register(ClientCommands.literal("dltrack").executes(ctx -> { MobTrackScreen.openNextTick = true; return 1; }).then(ClientCommands.argument("profile", com.mojang.brigadier.arguments.StringArgumentType.greedyString()).executes(ctx -> { String pr = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "profile").trim(); for (String k : MobTrackConfig.PROFILES.keySet()) { if (k.equalsIgnoreCase(pr)) { MobTrackConfig.activeProfile = k; MobTrackConfig.save(); chatMsg("§a[DianaLite] Switched tracker profile to §d" + k + "§a."); return 1; } } chatMsg("§c[DianaLite] Profile not found: §f" + pr); return 1; })));
                        dispatcher.register(ClientCommands.literal("dlprofit").executes(ctx -> { PartyCommands.printLocalProfit(); return 1; }));
            dispatcher.register(ClientCommands.literal("dlstats").executes(ctx -> { PartyCommands.printLocalStats(); return 1; }));
            dispatcher.register(ClientCommands.literal("dlsetstats").then(ClientCommands.argument("burrows", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0)).then(ClientCommands.argument("mobs", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0)).executes(ctx -> { int b = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "burrows"); int m = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "mobs"); PartyCommands.setBurrowAndMobStats(b, m); chatMsg("§a[DianaLite] Set Burrows to §f" + b + " §aand Mobs to §f" + m + "§a."); return 1; }))));
            dispatcher.register(ClientCommands.literal("dlprices")
                .executes(ctx -> { PriceTracker.printPrices(); return 1; })
                .then(ClientCommands.literal("refresh").executes(ctx -> { PriceTracker.forceRefresh(); ctx.getSource().sendFeedback(Component.literal("§a[DianaLite] Refreshing live Bazaar & AH prices...")); return 1; })));
            dispatcher.register(ClientCommands.literal("dls").executes(ctx -> { DianaSettingsScreen.pendingSearch = ""; return 1; }).then(ClientCommands.argument("query", com.mojang.brigadier.arguments.StringArgumentType.greedyString()).executes(ctx -> { DianaSettingsScreen.pendingSearch = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "query"); return 1; })));
            dispatcher.register(ClientCommands.literal("dianalitesearch").executes(ctx -> { DianaSettingsScreen.pendingSearch = ""; return 1; }).then(ClientCommands.argument("query", com.mojang.brigadier.arguments.StringArgumentType.greedyString()).executes(ctx -> { DianaSettingsScreen.pendingSearch = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "query"); return 1; })));
            dispatcher.register(ClientCommands.literal("dlpause").executes(ctx -> { PartyCommands.togglePause(); return 1; }));
            dispatcher.register(ClientCommands.literal("dlreset").executes(ctx -> { PartyCommands.resetSession(); ctx.getSource().sendFeedback(Component.literal("§a[DianaLite] Reset session stats & profit.")); return 1; }));
            dispatcher.register(ClientCommands.literal("dlwarp").executes(ctx -> { WaypointManager.warpToLatest(); return 1; }));
            dispatcher.register(ClientCommands.literal("dlclear").executes(ctx -> { WaypointManager.clearAll(); ctx.getSource().sendFeedback(Component.literal("§a[DianaLite] Cleared all waypoints.")); return 1; }));
            dispatcher.register(ClientCommands.literal("dldebug").executes(ctx -> {
                Minecraft mc = Minecraft.getInstance();
                String pos = mc.player != null ? mc.player.blockPosition().toShortString() : "null";
                String hand = mc.player != null ? mc.player.getMainHandItem().getHoverName().getString() : "none";
                String snap = "[DianaLite Debug] hub=" + PartyCommands.isInHub() + " pos=" + pos + " hand=" + hand + " | cfg(rareMob=" + DianaConfig.rareMobWaypoints + ",hitbox=" + DianaConfig.elusiveMobHitbox + ",cocoon=" + DianaConfig.cocoonAlertMode + ",killTime=" + DianaConfig.killTimeMode + ")";
                mc.keyboardHandler.setClipboard(snap);
                chatMsg("§d§l[DianaLite] §aCopied debug snapshot to clipboard! Paste with Ctrl+V.");
                return 1;
            }));
            dispatcher.register(ClientCommands.literal("dltestvg").executes(ctx -> { VoidgloomTracker.triggerTest(); chatMsg("§5[DianaLite] Testing Voidgloom HUD for 8s."); return 1; }));
            dispatcher.register(ClientCommands.literal("dltestcocoon").executes(ctx -> { Minecraft mc = Minecraft.getInstance(); if (mc.player != null) { LootshareTracker.startTrackingMob("Manticore", "Teammate1"); LootshareTracker.setLastRareMobPos(mc.player.position()); if (DianaConfig.cocoonAlertMode == 2 && mc.getConnection() != null) mc.getConnection().sendCommand("pc Manticore got COCOONED! Hit it again!"); else chatMsg("§d§l[DianaLite] §eManticore §dgot COCOONED! Hit it again! (mode=" + DianaConfig.cocoonAlertMode + ")"); } return 1; }));
            dispatcher.register(ClientCommands.literal("dlsphinx").executes(ctx -> { SphinxSolver.triggerAnswer(Minecraft.getInstance()); return 1; }));
            dispatcher.register(ClientCommands.literal("dltest").executes(ctx -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.player != null) {
                    int x = (int) mc.player.getX() + 12, y = (int) mc.player.getY() + 1, z = (int) mc.player.getZ() + 12;
                    String fakeSpawn = "Party > [MVP+] TestPlayer: [SBO] x: " + x + ", y: " + y + ", z: " + z + " | Minos Inquisitor";
                    WaypointManager.onChatMessage(fakeSpawn);
                    LootshareTracker.onChatMessage(fakeSpawn);
                    LootshareTracker.onChatMessage("Party > [MVP+] Teammate1: Lootshare Secured");
                    chatMsg("§a[DianaLite] Simulated [SBO] Inquisitor waypoint + Lootshare HUD!");
                }
                return 1;
            }));
        });
    }
}
