package com.leclowndu93150.loottickets.client;

import com.leclowndu93150.loottickets.network.ClientLootTableCache;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Isolated client-side helper for resolving, formatting, and rendering structure names on
 * Loot Ticket tooltips and JEI cards without loading client classes on dedicated servers.
 */
public final class ClientStructureHelper {

    private static final int MAX_EXPANDED_TOOLTIP_STRUCTURES = 10;

    private ClientStructureHelper() {}

    public static List<String> getFormattedStructures(ResourceLocation lootTable) {
        List<String> raw = ClientLootTableCache.getStructures(lootTable);
        if (raw.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<String> formatted = new LinkedHashSet<>();
        for (String entry : raw) {
            formatted.add(formatStructureEntry(entry));
        }
        return new ArrayList<>(formatted);
    }

    public static String formatStructureEntry(String entry) {
        int colon = entry.indexOf(':');
        if (colon < 0) {
            return entry;
        }
        String ns = entry.substring(0, colon);
        String path = entry.substring(colon + 1);

        String directKey = "structure." + ns + "." + path;
        if (I18n.exists(directKey)) {
            return I18n.get(directKey);
        }
        String dottedKey = "structure." + ns + "." + path.replace('/', '.');
        if (I18n.exists(dottedKey)) {
            return I18n.get(dottedKey);
        }

        String[] segments = path.split("/");
        StringBuilder result = new StringBuilder();
        for (int s = 0; s < segments.length; s++) {
            if (s > 0) {
                result.append(" - ");
            }
            String[] words = segments[s].split("_");
            boolean firstWord = true;
            for (String word : words) {
                if (word.isEmpty()) continue;
                if (!firstWord) {
                    result.append(' ');
                }
                firstWord = false;
                result.append(Character.toUpperCase(word.charAt(0)));
                if (word.length() > 1) {
                    result.append(word.substring(1));
                }
            }
        }
        return result.toString();
    }

    public static void appendStructureTooltip(ResourceLocation lootTable, List<Component> tooltipComponents) {
        List<String> structures = getFormattedStructures(lootTable);
        if (structures.isEmpty()) {
            return;
        }

        if (structures.size() <= 2) {
            tooltipComponents.add(
                Component.translatable("tooltip.loottickets.loot_ticket.found_in")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(String.join(", ", structures)).withStyle(ChatFormatting.AQUA))
            );
        } else if (!Screen.hasShiftDown()) {
            tooltipComponents.add(
                Component.translatable("tooltip.loottickets.loot_ticket.found_in")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(structures.get(0) + ", " + structures.get(1)).withStyle(ChatFormatting.AQUA))
                    .append(
                        Component.translatable("tooltip.loottickets.loot_ticket.found_in_more", structures.size() - 2)
                            .withStyle(ChatFormatting.DARK_GRAY)
                    )
            );
        } else {
            tooltipComponents.add(
                Component.translatable("tooltip.loottickets.loot_ticket.found_in_header")
                    .withStyle(ChatFormatting.GRAY)
            );
            int shown = Math.min(structures.size(), MAX_EXPANDED_TOOLTIP_STRUCTURES);
            for (int i = 0; i < shown; i++) {
                tooltipComponents.add(
                    Component.literal(" \u2022 " + structures.get(i))
                        .withStyle(ChatFormatting.AQUA)
                );
            }
            if (structures.size() > MAX_EXPANDED_TOOLTIP_STRUCTURES) {
                tooltipComponents.add(
                    Component.translatable("gui.loottickets.jei.structures_more", structures.size() - MAX_EXPANDED_TOOLTIP_STRUCTURES)
                        .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC)
                );
            }
        }
    }
}
