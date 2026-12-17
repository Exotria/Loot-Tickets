package com.leclowndu93150.loottickets.mixin;

import com.leclowndu93150.loottickets.event.MobTicketExtractionHandler;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts {@link LivingEntity#dropFromLootTable} at HEAD so Mob Ticket Extraction
 * replaces ONLY the entity's loot-table drops with a Loot Ticket while leaving
 * {@code dropEquipment()} and {@code dropCustomDeathLoot()} (such as picked-up player gear) intact.
 */
@Mixin(LivingEntity.class)
public class LivingEntityLootMixin {

    @Inject(method = "dropFromLootTable", at = @At("HEAD"), cancellable = true)
    private void loottickets$extractMobLootTicket(DamageSource damageSource, boolean hitByPlayer, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (MobTicketExtractionHandler.tryDropLootTicket(self, damageSource)) {
            ci.cancel();
        }
    }
}
