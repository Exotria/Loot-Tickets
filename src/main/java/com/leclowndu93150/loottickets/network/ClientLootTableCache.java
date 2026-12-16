package com.leclowndu93150.loottickets.network;

import com.leclowndu93150.loottickets.util.LootTableStructureResolver;
import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ClientLootTableCache {

    private static Map<ResourceLocation, List<LootTableSyncPayload.LootEntryData>> cachedLootTables = new ConcurrentHashMap<>();
    private static Map<ResourceLocation, List<String>> cachedStructures = new ConcurrentHashMap<>();

    public static void setLootTables(Map<ResourceLocation, List<LootTableSyncPayload.LootEntryData>> lootTables) {
        cachedLootTables = new ConcurrentHashMap<>(lootTables);
    }

    public static Map<ResourceLocation, List<LootTableSyncPayload.LootEntryData>> getLootTables() {
        return Collections.unmodifiableMap(cachedLootTables);
    }

    public static void setStructures(Map<ResourceLocation, List<String>> structures) {
        cachedStructures = new ConcurrentHashMap<>(structures);
    }

    public static List<String> getStructures(ResourceLocation lootTable) {
        List<String> resolved = cachedStructures.get(lootTable);
        if (resolved != null && !resolved.isEmpty()) {
            return resolved;
        }
        return LootTableStructureResolver.getVanillaFallback(lootTable);
    }

    public static void clear() {
        cachedLootTables.clear();
        cachedStructures.clear();
    }
}
