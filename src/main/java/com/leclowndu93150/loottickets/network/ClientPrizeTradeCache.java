package com.leclowndu93150.loottickets.network;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.prize.PrizeTrade;

import java.util.List;

public class ClientPrizeTradeCache {

    private static boolean synced = false;
    private static boolean enabled = true;
    private static boolean spawnerCraftingEnabled = true;
    private static int spawnerTradeCost = 4;
    private static int crucibleLevelsPerBatch = 30;
    private static List<PrizeTrade> prizeTrades = List.of();

    public static void set(boolean isEnabled, boolean isSpawnerCraftingEnabled, int spawnerCost,
                           int crucibleLevels, List<PrizeTrade> trades) {
        enabled = isEnabled;
        spawnerCraftingEnabled = isSpawnerCraftingEnabled;
        spawnerTradeCost = Math.max(1, spawnerCost);
        crucibleLevelsPerBatch = Math.max(1, crucibleLevels);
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

    public static int getCrucibleLevelsPerBatch() {
        return synced ? crucibleLevelsPerBatch : Config.crucibleLevelsPerBatch;
    }

    public static List<PrizeTrade> getPrizeTrades() {
        return synced ? prizeTrades : Config.prizeTrades;
    }

    public static void clear() {
        synced = false;
        enabled = true;
        spawnerCraftingEnabled = true;
        spawnerTradeCost = 4;
        crucibleLevelsPerBatch = 30;
        prizeTrades = List.of();
    }
}
