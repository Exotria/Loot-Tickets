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

    private static final int HOSTILE_OUTLINE_COLOR = 0xE866FF; // Vivid amethyst for hostile threats
    private static final int PASSIVE_OUTLINE_COLOR = 0x6CE8FF; // Cool ice-cyan for neutral/passive mobs

    private static boolean cachedNightVision = false;
    private static boolean cachedClearUnderwater = false;
    private static boolean cachedClearLava = false;
    private static boolean cachedMobOutlines = false;

    public static boolean hasSunglassesNightVision() {
        return cachedNightVision;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) {
            cachedNightVision = false;
            cachedClearUnderwater = false;
            cachedClearLava = false;
            cachedMobOutlines = false;
            return;
        }
        cachedNightVision = ChilledSunglassesItem.hasEquippedUpgrade(player, SunglassesUpgrades::nightVisionEnabled);
        cachedClearUnderwater = ChilledSunglassesItem.hasEquippedUpgrade(player, SunglassesUpgrades::clearUnderwater);
        cachedClearLava = ChilledSunglassesItem.hasEquippedUpgrade(player, SunglassesUpgrades::clearLava);
        cachedMobOutlines = ChilledSunglassesItem.hasEquippedUpgrade(player, SunglassesUpgrades::isMobOutlinesActive);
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
        double range = Math.max(8, com.leclowndu93150.loottickets.Config.echoSightRange);
        return entity.distanceToSqr(player) <= range * range;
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
            // Skip vanilla dark fade-in immediately, keeping a gentle aquatic haze (~20 block clear -> ~64 block soft fog)
            float renderDist = mc.gameRenderer.getRenderDistance();
            float farDist = Math.min(64.0F, Math.max(32.0F, renderDist));
            float nearDist = Math.min(20.0F, farDist * 0.35F);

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
