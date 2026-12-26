package com.leclowndu93150.loottickets.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;

/**
 * Isolated client-side bridge so TicketExtractorItem and ChilledSunglassesItem never load
 * Minecraft Screen classes on dedicated servers.
 */
public final class WandGlassesClientHelper {

    private WandGlassesClientHelper() {}

    public static void openScreen(InteractionHand hand, boolean startOnGlassesTab) {
        Minecraft.getInstance().setScreen(new WandGlassesConfigScreen(hand, startOnGlassesTab));
    }
}
