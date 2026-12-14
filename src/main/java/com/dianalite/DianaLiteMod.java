package com.dianalite;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import org.lwjgl.glfw.GLFW;

public class DianaLiteMod implements ClientModInitializer {
    public static KeyMapping clearWaypointsKey;
    public static KeyMapping sphinxAnswerKey;

    @Override
    public void onInitializeClient() {
        clearWaypointsKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.dianalite.clear_waypoints",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_UNKNOWN,
                KeyMapping.Category.MISC
        ));

        sphinxAnswerKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.dianalite.sphinx_answer",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_UNKNOWN,
                KeyMapping.Category.MISC
        ));

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay) return;
            String raw = message.getString();
            WaypointManager.onChatMessage(raw);
            LootshareTracker.onChatMessage(raw);
            SphinxSolver.onChatMessage(message, raw);
        });

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (world.isClientSide() && entity != null) {
                LootshareTracker.onPlayerAttack(entity);
            }
            return InteractionResult.PASS;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (clearWaypointsKey.consumeClick()) {
                WaypointManager.clearAll();
                if (client.player != null) {
                    client.player.displayClientMessage(Component.literal("§a[DianaLite] Cleared all waypoints."), false);
                }
            }
            while (sphinxAnswerKey.consumeClick()) {
                SphinxSolver.triggerAnswer(client);
            }
            WaypointManager.tick(client);
            LootshareTracker.tick(client);
        });

        WorldRenderEvents.AFTER_TRANSLUCENT.register(WaypointManager::render);
        HudRenderCallback.EVENT.register(LootshareTracker::renderHud);

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommandManager.literal("dlclear")
                    .executes(ctx -> {
                        WaypointManager.clearAll();
                        ctx.getSource().sendFeedback(Component.literal("§a[DianaLite] Cleared all waypoints."));
                        return 1;
                    }));
            dispatcher.register(ClientCommandManager.literal("dlsphinx")
                    .executes(ctx -> {
                        SphinxSolver.triggerAnswer(Minecraft.getInstance());
                        return 1;
                    }));
        });
    }
}
