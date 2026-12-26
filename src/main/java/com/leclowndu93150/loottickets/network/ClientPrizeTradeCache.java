package com.leclowndu93150.loottickets.network;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.prize.PrizeTrade;

import java.util.List;

public class ClientPrizeTradeCache {

    private static boolean synced = false;
    private static boolean enabled = true;
    private static boolean spawnerCraftingEnabled = true;
    private static int spawnerTradeCost = 4;
    private static boolean mobToSpawnerEnabled = true;
    private static int mobToSpawnerCost = 64;
    private static boolean structureBlockRedemptionEnabled = true;
    private static int crucibleLevelsPerBatch = 100;
    private static int crucibleCursesPerBatch = 5;
    private static List<PrizeTrade> prizeTrades = List.of();

    public static void set(
        boolean isEnabled,
        boolean isSpawnerCraftingEnabled,
        int spawnerCost,
        boolean isMobToSpawnerEnabled,
        int mobSpawnerCost,
        boolean isStructureBlockEnabled,
        int crucibleLevels,
        int crucibleCurses,
        List<PrizeTrade> trades
    ) {
        enabled = isEnabled;
        spawnerCraftingEnabled = isSpawnerCraftingEnabled;
        spawnerTradeCost = Math.max(1, spawnerCost);
        mobToSpawnerEnabled = isMobToSpawnerEnabled;
        mobToSpawnerCost = Math.max(1, mobSpawnerCost);
        structureBlockRedemptionEnabled = isStructureBlockEnabled;
        crucibleLevelsPerBatch = Math.max(1, crucibleLevels);
        crucibleCursesPerBatch = Math.max(1, crucibleCurses);
        prizeTrades = List.copyOf(trades);
        synced = true;
    }

    public static boolean isEnabled() {
        return synced ? enabled : Config.enablePrizeTrades;
    }

    public static boolean isSpawnerCraftingEnabled() {
        return synced ? spawnerCraftingEnabled : Config.enableSpawnerCrafting;
    }

    public static int getSpawnerTradeCost() {
        return synced ? spawnerTradeCost : Config.spawnerTradeCost;
    }

    public static boolean isMobToSpawnerEnabled() {
        return synced ? mobToSpawnerEnabled : Config.enableMobTicketSpawnerCrafting;
    }

    public static int getMobToSpawnerCost() {
        return synced ? mobToSpawnerCost : Config.mobTicketSpawnerCost;
    }

    public static boolean isStructureBlockRedemptionEnabled() {
        return synced ? structureBlockRedemptionEnabled : Config.enableStructureBlockRedemption;
    }

    public static int getCrucibleLevelsPerBatch() {
        return synced ? crucibleLevelsPerBatch : Config.crucibleLevelsPerBatch;
    }

    public static int getCrucibleCursesPerBatch() {
        return synced ? crucibleCursesPerBatch : Config.crucibleCursesPerBatch;
    }

    public static List<PrizeTrade> getPrizeTrades() {
        return synced ? prizeTrades : Config.prizeTrades;
    }

    public static void clear() {
        synced = false;
        enabled = true;
        spawnerCraftingEnabled = true;
        spawnerTradeCost = 4;
        mobToSpawnerEnabled = true;
        mobToSpawnerCost = 64;
        structureBlockRedemptionEnabled = true;
        crucibleLevelsPerBatch = 100;
        crucibleCursesPerBatch = 5;
        prizeTrades = List.of();
    }
}
