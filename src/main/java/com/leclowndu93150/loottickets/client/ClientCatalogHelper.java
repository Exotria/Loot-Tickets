package com.leclowndu93150.loottickets.client;

import com.leclowndu93150.loottickets.catalog.CatalogKey;
import com.leclowndu93150.loottickets.network.ClientCatalogCache;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Isolated client-side helper for appending Ticket Catalog research badges
 * (Uncataloged / Cataloged X/N / Blueprint Unlocked) onto ticket tooltips.
 */
public final class ClientCatalogHelper {

    private ClientCatalogHelper() {}

    public static void appendLootTicketBadge(ResourceLocation lootTableId, List<Component> tooltipComponents) {
        if (!ClientCatalogCache.isSynced() || lootTableId == null) {
            return;
        }
        appendBadge(CatalogKey.fromLootTable(lootTableId), tooltipComponents);
    }

    public static void appendSpawnerTicketBadge(ResourceLocation entityId, List<Component> tooltipComponents) {
        if (!ClientCatalogCache.isSynced() || entityId == null) {
            return;
        }
        appendBadge(CatalogKey.spawner(entityId), tooltipComponents);
    }

    private static void appendBadge(CatalogKey key, List<Component> tooltipComponents) {
        int count = ClientCatalogCache.getTurnInCount(key);
        int threshold = ClientCatalogCache.getThreshold(key);
        if (count <= 0) {
            tooltipComponents.add(
                Component.translatable("tooltip.loottickets.catalog.uncataloged")
                    .withStyle(ChatFormatting.YELLOW)
            );
        } else if (count < threshold) {
            tooltipComponents.add(
                Component.translatable("tooltip.loottickets.catalog.progress", count, threshold)
                    .withStyle(ChatFormatting.AQUA)
            );
        } else {
            tooltipComponents.add(
                Component.translatable("tooltip.loottickets.catalog.blueprint_unlocked")
                    .withStyle(ChatFormatting.GREEN)
            );
        }
    }
}
