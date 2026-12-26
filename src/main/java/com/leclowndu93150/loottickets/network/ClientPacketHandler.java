package com.leclowndu93150.loottickets.network;

import com.leclowndu93150.loottickets.block.PrizeCounterMenu;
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
        if (mc.player != null && mc.player.containerMenu instanceof PrizeCounterMenu menu) {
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

    public static void onCatalogReceived() {
        if (ModList.get().isLoaded("jei")) {
            try {
                Class<?> clazz = Class.forName("com.leclowndu93150.loottickets.compat.jei.LootTicketsJEIPlugin");
                clazz.getMethod("onCatalogReceived").invoke(null);
            } catch (Exception ignored) {
            }
        }
    }

    public static void onTrailSplineReceived(TrailSplinePayload payload) {
        com.leclowndu93150.loottickets.client.TrailSplineRenderer.setSpline(
            payload.dimensionId(),
            payload.waypoints(),
            payload.forward()
        );
    }

    public static void onSunglassesVisionReceived(SunglassesVisionSyncPayload payload) {
        com.leclowndu93150.loottickets.client.SunglassesVisionRenderer.update(payload);
    }
}
