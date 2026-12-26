package com.leclowndu93150.loottickets.mixin;

import com.leclowndu93150.loottickets.client.SunglassesClientEvents;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Grants Chilled Sunglasses Night Vision in the lightmap without applying a MobEffect
 * (preventing inventory potion cards from shifting JEI off to the side).
 */
@Mixin(LightTexture.class)
public class LightTextureMixin {

    @Redirect(
        method = "updateLightTexture",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;hasEffect(Lnet/minecraft/core/Holder;)Z"
        )
    )
    private boolean loottickets$hasNightVision(LocalPlayer player, Holder<MobEffect> effect) {
        if (effect == MobEffects.NIGHT_VISION && SunglassesClientEvents.hasSunglassesNightVision()) {
            return true;
        }
        return player.hasEffect(effect);
    }
}
