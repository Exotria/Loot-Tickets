package com.leclowndu93150.loottickets.client;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.component.SunglassesUpgrades;
import com.leclowndu93150.loottickets.item.ChilledSunglassesItem;
import com.mojang.blaze3d.shaders.FogShape;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Client-side rendering effects for upgraded Chilled Sunglasses:
 *  - Clear Underwater Vision: eliminates heavy initial bobbing fog and murky distance fog underwater
 *  - Clear Lava Vision: clears thick opaque lava fog when submerged in lava
 *  - Echo Sight (Mob Outlines): reveals nearby living mob outlines through walls within 32 blocks
 */
@EventBusSubscriber(modid = LootTickets.MODID, value = Dist.CLIENT)
public class SunglassesClientEvents {

    private static final double MOB_OUTLINE_RANGE_SQ = 32.0 * 32.0;
    private static final int HOSTILE_OUTLINE_COLOR = 0xE866FF; // Vivid amethyst for hostile threats
    private static final int PASSIVE_OUTLINE_COLOR = 0x6CE8FF; // Cool ice-cyan for neutral/passive mobs

    private static boolean cachedClearUnderwater = false;
    private static boolean cachedClearLava = false;
    private static boolean cachedMobOutlines = false;

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) {
            cachedClearUnderwater = false;
            cachedClearLava = false;
            cachedMobOutlines = false;
            return;
        }
        cachedClearUnderwater = ChilledSunglassesItem.hasEquippedUpgrade(player, SunglassesUpgrades::clearUnderwater);
        cachedClearLava = ChilledSunglassesItem.hasEquippedUpgrade(player, SunglassesUpgrades::clearLava);
        cachedMobOutlines = ChilledSunglassesItem.hasEquippedUpgrade(player, SunglassesUpgrades::mobOutlines);
    }

    public static boolean shouldHighlightMob(Entity entity) {
        if (!cachedMobOutlines || !(entity instanceof LivingEntity living)) {
            return false;
        }
        if (entity instanceof ArmorStand || entity.isSpectator() || !living.isAlive()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || entity == player) {
            return false;
        }
        return entity.distanceToSqr(player) <= MOB_OUTLINE_RANGE_SQ;
    }

    public static int getHighlightColor(Entity entity) {
        return (entity instanceof Enemy) ? HOSTILE_OUTLINE_COLOR : PASSIVE_OUTLINE_COLOR;
    }

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }

        if (event.getType() == FogType.WATER && cachedClearUnderwater) {
            // Push underwater fog out to nearly full render distance immediately on frame 1 (bypassing slow waterVisionTime ramp)
            float renderDist = Math.max(96.0F, mc.gameRenderer.getRenderDistance());
            float farDist = Math.max(event.getFarPlaneDistance(), renderDist * 0.95F);
            float nearDist = Math.max(event.getNearPlaneDistance(), farDist * 0.35F);

            event.setNearPlaneDistance(nearDist);
            event.setFarPlaneDistance(farDist);
            event.setFogShape(FogShape.SPHERE);
            event.setCanceled(true);
        } else if (event.getType() == FogType.LAVA && cachedClearLava) {
            // Clear opaque lava fog so submerged structures/terrain are clearly visible
            float renderDist = Math.max(64.0F, mc.gameRenderer.getRenderDistance());
            float farDist = Math.max(event.getFarPlaneDistance(), renderDist * 0.75F);
            float nearDist = Math.max(event.getNearPlaneDistance(), farDist * 0.25F);

            event.setNearPlaneDistance(nearDist);
            event.setFarPlaneDistance(farDist);
            event.setFogShape(FogShape.SPHERE);
            event.setCanceled(true);
        }
    }
}
