package com.leclowndu93150.loottickets.event;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.component.SunglassesUpgrades;
import com.leclowndu93150.loottickets.item.ChilledSunglassesItem;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/**
 * Handles gameplay effects for upgraded Chilled Sunglasses on the NeoForge game event bus.
 */
@EventBusSubscriber(modid = LootTickets.MODID)
public class SunglassesEventHandler {

    @SubscribeEvent
    public static void onEffectApplicable(MobEffectEvent.Applicable event) {
        MobEffectInstance effect = event.getEffectInstance();
        if (effect == null) {
            return;
        }
        if (!effect.is(MobEffects.BLINDNESS) && !effect.is(MobEffects.DARKNESS)) {
            return;
        }
        if (ChilledSunglassesItem.hasEquippedUpgrade(event.getEntity(), SunglassesUpgrades::blindnessImmunity)) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }
}
