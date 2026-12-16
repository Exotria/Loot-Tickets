package com.leclowndu93150.loottickets.event;

import com.leclowndu93150.loottickets.registry.ModItems;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurio;
import top.theillusivec4.curios.api.type.capability.ICurioItem;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;

import java.util.Optional;

public class CuriosHelper {

    private static final int NIGHT_VISION_DURATION = 400; // 20s; refreshed above 300 ticks to prevent <10s flicker
    private static final int NIGHT_VISION_REFRESH_THRESHOLD = 300;

    public static void registerCurios() {
        CuriosApi.registerCurio(ModItems.CHILLED_SUNGLASSES.get(), new ICurioItem() {
            @Override
            public void onEquip(SlotContext slotContext, ItemStack prevStack, ItemStack stack) {
                applyNightVision(slotContext.entity());
            }

            @Override
            public void curioTick(SlotContext slotContext, ItemStack stack) {
                LivingEntity entity = slotContext.entity();
                if (entity.level().isClientSide) {
                    return;
                }
                MobEffectInstance existing = entity.getEffect(MobEffects.NIGHT_VISION);
                if (existing == null || existing.getDuration() < NIGHT_VISION_REFRESH_THRESHOLD) {
                    applyNightVision(entity);
                }
            }

            @Override
            public void onUnequip(SlotContext slotContext, ItemStack newStack, ItemStack stack) {
                LivingEntity entity = slotContext.entity();
                if (entity.level().isClientSide) {
                    return;
                }
                if (newStack.is(ModItems.CHILLED_SUNGLASSES.get())) {
                    return;
                }
                if (hasEquippedSunglasses(entity)) {
                    return;
                }
                MobEffectInstance existing = entity.getEffect(MobEffects.NIGHT_VISION);
                if (existing != null && existing.isAmbient() && !existing.isVisible() && existing.getDuration() <= NIGHT_VISION_DURATION) {
                    entity.removeEffect(MobEffects.NIGHT_VISION);
                }
            }

            @Override
            public boolean canEquipFromUse(SlotContext slotContext, ItemStack stack) {
                return true;
            }

            @Override
            public ICurio.SoundInfo getEquipSound(SlotContext slotContext, ItemStack stack) {
                return new ICurio.SoundInfo(SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 1.3F);
            }
        });
    }

    private static void applyNightVision(LivingEntity entity) {
        if (entity.level().isClientSide) {
            return;
        }
        entity.addEffect(new MobEffectInstance(
            MobEffects.NIGHT_VISION,
            NIGHT_VISION_DURATION,
            0,
            true,
            false,
            true
        ));
    }

    private static boolean hasEquippedSunglasses(LivingEntity entity) {
        return CuriosApi.getCuriosInventory(entity)
            .flatMap(handler -> handler.findFirstCurio(stack -> stack.is(ModItems.CHILLED_SUNGLASSES.get())))
            .isPresent();
    }

    public static ItemStack findTicketBagInCurios(Player player) {
        Optional<ICuriosItemHandler> curiosInventory = CuriosApi.getCuriosInventory(player);
        if (curiosInventory.isPresent()) {
            var handler = curiosInventory.get();
            var result = handler.findFirstCurio(stack -> stack.is(ModItems.TICKET_BAG.get()));
            if (result.isPresent()) {
                return result.get().stack();
            }
        }
        return ItemStack.EMPTY;
    }
}
