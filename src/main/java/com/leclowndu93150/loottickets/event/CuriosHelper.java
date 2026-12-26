package com.leclowndu93150.loottickets.event;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.leclowndu93150.loottickets.component.SunglassesUpgrades;
import com.leclowndu93150.loottickets.item.ChilledSunglassesItem;
import com.leclowndu93150.loottickets.registry.ModItems;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurio;
import top.theillusivec4.curios.api.type.capability.ICurioItem;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;

import java.util.Optional;
import java.util.function.Predicate;

public class CuriosHelper {

    private static final int NIGHT_VISION_DURATION = 400; // 20s; refreshed above 300 ticks to prevent <10s flicker
    private static final int NIGHT_VISION_REFRESH_THRESHOLD = 300;
    private static final double THAUMATURGE_GOGGLES_VIS_DISCOUNT = 0.05; // Matches Goggles of Revealing 5% discount

    public static void registerCurios() {
        CuriosApi.registerCurio(ModItems.CHILLED_SUNGLASSES.get(), new ICurioItem() {
            @Override
            public void onEquip(SlotContext slotContext, ItemStack prevStack, ItemStack stack) {
                ChilledSunglassesItem.ensureThaumaturgeRevealingComponent(stack);
                LivingEntity entity = slotContext.entity();
                SunglassesUpgrades upgrades = ChilledSunglassesItem.getUpgrades(stack);
                if (upgrades.nightVisionEnabled()) {
                    applyNightVision(entity);
                } else {
                    clearAmbientNightVision(entity);
                }
                if (upgrades.blindnessImmunity()) {
                    clearBlindnessEffects(entity);
                }
            }

            @Override
            public void curioTick(SlotContext slotContext, ItemStack stack) {
                LivingEntity entity = slotContext.entity();
                if (entity.level().isClientSide) {
                    return;
                }
                SunglassesUpgrades upgrades = ChilledSunglassesItem.getUpgrades(stack);
                if (upgrades.nightVisionEnabled()) {
                    MobEffectInstance existing = entity.getEffect(MobEffects.NIGHT_VISION);
                    if (existing == null || existing.getDuration() < NIGHT_VISION_REFRESH_THRESHOLD) {
                        applyNightVision(entity);
                    }
                } else {
                    clearAmbientNightVision(entity);
                }
                if (upgrades.blindnessImmunity()) {
                    clearBlindnessEffects(entity);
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
                if (ChilledSunglassesItem.isWearingSunglasses(entity)) {
                    return;
                }
                clearAmbientNightVision(entity);
            }

            @Override
            public Multimap<Holder<Attribute>, AttributeModifier> getAttributeModifiers(
                SlotContext slotContext,
                ResourceLocation id,
                ItemStack stack
            ) {
                Multimap<Holder<Attribute>, AttributeModifier> modifiers = HashMultimap.create();
                if (ChilledSunglassesItem.getUpgrades(stack).gogglesOfRevealing()) {
                    BuiltInRegistries.ATTRIBUTE
                        .getHolder(ChilledSunglassesItem.THAUMATURGE_VIS_DISCOUNT_ATTRIBUTE_ID)
                        .ifPresent(attr -> modifiers.put(
                            attr,
                            new AttributeModifier(id, THAUMATURGE_GOGGLES_VIS_DISCOUNT, AttributeModifier.Operation.ADD_VALUE)
                        ));
                }
                return modifiers;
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

    private static void clearAmbientNightVision(LivingEntity entity) {
        if (entity.level().isClientSide) {
            return;
        }
        MobEffectInstance existing = entity.getEffect(MobEffects.NIGHT_VISION);
        if (existing != null && existing.isAmbient() && !existing.isVisible() && existing.getDuration() <= NIGHT_VISION_DURATION) {
            entity.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    private static void clearBlindnessEffects(LivingEntity entity) {
        if (entity.level().isClientSide) {
            return;
        }
        if (entity.hasEffect(MobEffects.BLINDNESS)) {
            entity.removeEffect(MobEffects.BLINDNESS);
        }
        if (entity.hasEffect(MobEffects.DARKNESS)) {
            entity.removeEffect(MobEffects.DARKNESS);
        }
    }

    public static ItemStack findEquippedSunglasses(LivingEntity entity) {
        return CuriosApi.getCuriosInventory(entity)
            .flatMap(handler -> handler.findFirstCurio(stack -> stack.is(ModItems.CHILLED_SUNGLASSES.get())))
            .map(slotResult -> slotResult.stack())
            .orElse(ItemStack.EMPTY);
    }

    public static boolean hasEquippedSunglasses(LivingEntity entity) {
        return !findEquippedSunglasses(entity).isEmpty();
    }

    public static boolean hasEquippedSunglassesUpgrade(LivingEntity entity, Predicate<SunglassesUpgrades> predicate) {
        ItemStack stack = findEquippedSunglasses(entity);
        return !stack.isEmpty() && predicate.test(ChilledSunglassesItem.getUpgrades(stack));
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
