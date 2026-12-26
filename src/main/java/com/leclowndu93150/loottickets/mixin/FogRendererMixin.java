package com.leclowndu93150.loottickets.mixin;

import com.leclowndu93150.loottickets.client.SunglassesClientEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Matches fog brightness to effect-free Chilled Sunglasses Night Vision without adding a MobEffect.
 */
@Mixin(FogRenderer.class)
public class FogRendererMixin {

    @Redirect(
        method = "setupColor",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;hasEffect(Lnet/minecraft/core/Holder;)Z"
        )
    )
    private static boolean loottickets$hasNightVisionFog(LivingEntity entity, Holder<MobEffect> effect) {
        if (entity == Minecraft.getInstance().player
                && effect == MobEffects.NIGHT_VISION
                && SunglassesClientEvents.hasSunglassesNightVision()) {
            return true;
        }
        return entity.hasEffect(effect);
    }
}
