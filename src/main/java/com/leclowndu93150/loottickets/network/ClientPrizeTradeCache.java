package com.leclowndu93150.loottickets.network;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.prize.PrizeTrade;

import java.util.List;

public class ClientPrizeTradeCache {

    private static boolean synced = false;
    private static boolean enabled = true;
    private static List<PrizeTrade> prizeTrades = List.of();

    public static void set(boolean isEnabled, List<PrizeTrade> trades) {
        enabled = isEnabled;
        prizeTrades = List.copyOf(trades);
        synced = true;
    }

    public static boolean isEnabled() {
        return synced ? enabled : Config.enablePrizeTrades;
    }

    public static List<PrizeTrade> getPrizeTrades() {
        return synced ? prizeTrades : Config.prizeTrades;
    }

    public static void clear() {
        synced = false;
        enabled = true;
        prizeTrades = List.of();
    }
}
