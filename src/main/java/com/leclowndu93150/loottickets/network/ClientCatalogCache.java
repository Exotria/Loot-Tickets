package com.leclowndu93150.loottickets.network;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.catalog.CatalogKey;
import com.leclowndu93150.loottickets.catalog.DimensionCatalogRegistry;
import com.leclowndu93150.loottickets.catalog.PlayerCatalogData;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Client-side cache of the synced dimension catalog layout, player catalog progress,
 * and catalog/printer config values.
 */
public final class ClientCatalogCache {

    private static boolean synced = false;
    private static List<DimensionCatalogRegistry.DimensionCatalog> dimensions = List.of();
    private static PlayerCatalogData playerData = PlayerCatalogData.EMPTY;
    private static int chestBlueprintCost = 5;
    private static int mobBlueprintCost = 25;
    private static int spawnerBlueprintCost = 2;
    private static int discoveriesPerGelatin = 10;
    private static int printerGelatinCost = 1;

    private ClientCatalogCache() {}

    public static void set(CatalogSyncPayload payload) {
        dimensions = payload.dimensions();
        playerData = payload.playerData();
        chestBlueprintCost = Math.max(1, payload.chestBlueprintCost());
        mobBlueprintCost = Math.max(1, payload.mobBlueprintCost());
        spawnerBlueprintCost = Math.max(1, payload.spawnerBlueprintCost());
        discoveriesPerGelatin = Math.max(0, payload.discoveriesPerGelatin());
        printerGelatinCost = Math.max(1, payload.printerGelatinCost());
        synced = true;
    }

    public static boolean isSynced() {
        return synced;
    }

    public static List<DimensionCatalogRegistry.DimensionCatalog> getDimensions() {
        return dimensions;
    }

    public static PlayerCatalogData getPlayerData() {
        return playerData;
    }

    public static int getTurnInCount(CatalogKey key) {
        return playerData.getTurnInCount(key);
    }

    public static int getThreshold(CatalogKey.Kind kind) {
        return switch (kind) {
            case CHEST -> synced ? chestBlueprintCost : Math.max(1, Config.catalogChestBlueprintCost);
            case MOB -> synced ? mobBlueprintCost : Math.max(1, Config.catalogMobBlueprintCost);
            case SPAWNER -> synced ? spawnerBlueprintCost : Math.max(1, Config.catalogSpawnerBlueprintCost);
        };
    }

    public static int getThreshold(CatalogKey key) {
        return getThreshold(key.kind());
    }

    public static boolean isDiscovered(CatalogKey key) {
        return playerData.isDiscovered(key);
    }

    public static boolean isBlueprintUnlocked(CatalogKey key) {
        return playerData.hasBlueprintUnlocked(key, getThreshold(key));
    }

    public static int getDiscoveriesPerGelatin() {
        return synced ? discoveriesPerGelatin : Math.max(0, Config.catalogDiscoveriesPerGelatin);
    }

    public static int getPrinterGelatinCost() {
        return synced ? printerGelatinCost : Math.max(1, Config.printerGelatinCost);
    }

    public static List<CatalogKey> getUnlockedBlueprints() {
        return playerData.getUnlockedBlueprints(
            getThreshold(CatalogKey.Kind.CHEST),
            getThreshold(CatalogKey.Kind.MOB),
            getThreshold(CatalogKey.Kind.SPAWNER)
        );
    }

    public static int getDiscoveredCount(DimensionCatalogRegistry.DimensionCatalog dim) {
        int count = 0;
        for (CatalogKey key : dim.entries()) {
            if (isDiscovered(key)) {
                count++;
            }
        }
        return count;
    }

    public static boolean isDimensionComplete(DimensionCatalogRegistry.DimensionCatalog dim) {
        return !dim.entries().isEmpty() && getDiscoveredCount(dim) >= dim.entries().size();
    }

    public static boolean hasClaimedDimension(ResourceLocation dimId) {
        return playerData.hasClaimedDimension(dimId);
    }

    public static void clear() {
        synced = false;
        dimensions = List.of();
        playerData = PlayerCatalogData.EMPTY;
        chestBlueprintCost = 5;
        mobBlueprintCost = 25;
        spawnerBlueprintCost = 2;
        discoveriesPerGelatin = 10;
        printerGelatinCost = 1;
    }
}
