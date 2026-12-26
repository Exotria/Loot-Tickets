package com.leclowndu93150.loottickets.mixin;

import com.leclowndu93150.loottickets.client.SunglassesClientEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Returns full 1.0F night-vision scale for the local player when wearing Chilled Sunglasses
 * without an active Night Vision potion effect.
 */
@Mixin(GameRenderer.class)
public class GameRendererMixin {

    @Inject(method = "getNightVisionScale", at = @At("HEAD"), cancellable = true)
    private static void loottickets$sunglassesNightVisionScale(
        LivingEntity livingEntity,
        float partialTick,
        CallbackInfoReturnable<Float> cir
    ) {
        if (livingEntity == Minecraft.getInstance().player
                && !livingEntity.hasEffect(MobEffects.NIGHT_VISION)
                && SunglassesClientEvents.hasSunglassesNightVision()) {
            cir.setReturnValue(1.0F);
        }
    }
}
