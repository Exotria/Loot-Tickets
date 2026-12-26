package com.leclowndu93150.loottickets.item;

import com.leclowndu93150.loottickets.LootTickets;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Dedicated Mob Loot Ticket item ({@code loottickets:mob_ticket}) giving mob drops a distinct
 * clawed bounty-ticket silhouette and 2-layer mob-themed color tinting while remaining fully
 * interchangeable with legacy {@code entities/*} Loot Tickets.
 */
public class MobTicketItem extends LootTicketItem {

    public MobTicketItem(Properties properties) {
        super(properties);
    }

    public static ResourceLocation deriveEntityId(ResourceKey<LootTable> lootTable) {
        if (lootTable == null) {
            return ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "unknown");
        }
        ResourceLocation loc = lootTable.location();
        String path = loc.getPath();
        if (path.startsWith("entities/")) {
            return ResourceLocation.fromNamespaceAndPath(loc.getNamespace(), path.substring("entities/".length()));
        }
        int idx = path.indexOf("/entities/");
        if (idx >= 0) {
            return ResourceLocation.fromNamespaceAndPath(loc.getNamespace(), path.substring(idx + "/entities/".length()));
        }
        return loc;
    }

    public static int getPrimaryColor(ResourceKey<LootTable> lootTable) {
        if (lootTable == null) {
            return 0xFFE05263;
        }
        String path = lootTable.location().getPath();
        if (path.startsWith("entities/") || path.contains("/entities/")) {
            return SpawnerTicketItem.getPrimaryColor(deriveEntityId(lootTable));
        }
        return LootTicketItem.getColorForLootTable(lootTable);
    }

    public static int getSecondaryColor(ResourceKey<LootTable> lootTable) {
        if (lootTable == null) {
            return 0xFFFFD166;
        }
        String path = lootTable.location().getPath();
        if (path.startsWith("entities/") || path.contains("/entities/")) {
            return SpawnerTicketItem.getSecondaryColor(deriveEntityId(lootTable));
        }
        return 0xFFFFD166;
    }
}
