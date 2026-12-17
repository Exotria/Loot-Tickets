package com.leclowndu93150.loottickets.network;

import com.leclowndu93150.loottickets.block.RedemptionCenterMenu;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.ModList;

public class ClientPacketHandler {

    public static void onLootTablesReceived() {
        if (ModList.get().isLoaded("jei")) {
            try {
                Class<?> clazz = Class.forName("com.leclowndu93150.loottickets.compat.jei.LootTicketsJEIPlugin");
                clazz.getMethod("onLootTablesReceived").invoke(null);
            } catch (Exception ignored) {
            }
        }
    }

    public static void onPrizeTradesReceived() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.containerMenu instanceof RedemptionCenterMenu menu) {
            menu.onPrizeTradesUpdated();
        }
        if (ModList.get().isLoaded("jei")) {
            try {
                Class<?> clazz = Class.forName("com.leclowndu93150.loottickets.compat.jei.LootTicketsJEIPlugin");
                clazz.getMethod("onPrizeTradesReceived").invoke(null);
            } catch (Exception ignored) {
            }
        }
    }
}
