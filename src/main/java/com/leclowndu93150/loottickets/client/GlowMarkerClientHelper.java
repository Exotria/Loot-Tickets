package com.leclowndu93150.loottickets.client;

import com.leclowndu93150.loottickets.component.GlowMarkerData;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;

/**
 * Isolated client-side bridge so GlowMarkerItem never loads Minecraft Screen classes on dedicated servers.
 */
public final class GlowMarkerClientHelper {

    private GlowMarkerClientHelper() {}

    public static void openScreen(InteractionHand hand, GlowMarkerData currentData) {
        Minecraft.getInstance().setScreen(new GlowMarkerScreen(hand, currentData));
    }
}
