package com.leclowndu93150.loottickets.mixin;

import com.leclowndu93150.loottickets.client.SunglassesClientEvents;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class EntityOutlineColorMixin {

    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void loottickets$colorEchoSightOutline(CallbackInfoReturnable<Integer> cir) {
        Entity self = (Entity) (Object) this;
        if (self.level() != null
            && self.level().isClientSide
            && self.getTeam() == null
            && !self.isCurrentlyGlowing()
            && SunglassesClientEvents.shouldHighlightMob(self)) {
            cir.setReturnValue(SunglassesClientEvents.getHighlightColor(self));
        }
    }
}
