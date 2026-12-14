package com.dianalite;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import java.util.LinkedHashMap;
import java.util.Map;

public class SphinxSolver {
    private static final Map<String, String> RIDDLES = new LinkedHashMap<>();
    private static String pendingAnswer = null;
    private static String pendingCommand = null;

    static {
        RIDDLES.put("dark purple dye", "Dark Auction");
        RIDDLES.put("floors are there in the catacombs", "7");
        RIDDLES.put("junker joel collect", "Junk");
        RIDDLES.put("first type of slayer maddox", "Zombie");
        RIDDLES.put("use to kill pests", "Vacuum");
        RIDDLES.put("exclusive to the fishing festival", "Shark");
        RIDDLES.put("titanoboa found", "Backwater Bayou");
        RIDDLES.put("trevor the trapper found", "Mushroom Desert");
        RIDDLES.put("rarity comes after mythic", "Divine");
        RIDDLES.put("is not a pet", "Slime");
        RIDDLES.put("is not a type of gemstone", "Prismite");
        RIDDLES.put("lowest breaking power", "Ruby");
        RIDDLES.put("apply rod parts", "Roddy");
        RIDDLES.put("gold essence shop", "Marigold");
        RIDDLES.put("runs the chocolate factory", "Hoppity");
    }

    public static void onChatMessage(Component component, String raw) {
        String lower = raw.replaceAll("§.", "").toLowerCase();
        for (Map.Entry<String, String> entry : RIDDLES.entrySet()) {
            if (lower.contains(entry.getKey())) {
                pendingAnswer = entry.getValue();
                pendingCommand = null;
                Minecraft mc = Minecraft.getInstance();
                if (mc.player != null) {
                    mc.player.displayClientMessage(Component.literal("§6[DianaLite] §aSphinx Answer: §l" + pendingAnswer), false);
                }
                return;
            }
        }
        if (pendingAnswer != null) {
            extractMatchingClickCommand(component, pendingAnswer.toLowerCase());
        }
    }

    private static void extractMatchingClickCommand(Component comp, String targetAnswer) {
        String text = comp.getString().replaceAll("§.", "").trim().toLowerCase();
        Style style = comp.getStyle();
        if (style != null && style.getClickEvent() != null && text.contains(targetAnswer)) {
            ClickEvent event = style.getClickEvent();
            if (event instanceof ClickEvent.RunCommand(String command)) {
                pendingCommand = command.startsWith("/") ? command.substring(1) : command;
            }
        }
        for (Component sibling : comp.getSiblings()) {
            extractMatchingClickCommand(sibling, targetAnswer);
        }
    }

    public static void triggerAnswer(Minecraft mc) {
        if (mc.player == null || mc.getConnection() == null) return;
        if (pendingCommand != null) {
            mc.getConnection().sendCommand(pendingCommand);
            mc.player.displayClientMessage(Component.literal("§a[DianaLite] Answered Sphinx: §f" + pendingAnswer), false);
            pendingAnswer = null;
            pendingCommand = null;
        } else {
            mc.player.displayClientMessage(Component.literal("§c[DianaLite] No active Sphinx riddle found."), false);
        }
    }
}
