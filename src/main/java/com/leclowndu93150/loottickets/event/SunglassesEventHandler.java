package com.leclowndu93150.loottickets.event;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.component.SunglassesUpgrades;
import com.leclowndu93150.loottickets.item.ChilledSunglassesItem;
import com.leclowndu93150.loottickets.registry.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles gameplay effects for Chilled Sunglasses (both vanilla Helmet slot fallback and Curios slot):
 *  - Night Vision & Blindness/Darkness clearing when worn in vanilla Helmet slot
 *  - Blindness & Darkness immunity when upgraded (Helmet or Curios)
 *  - Thaumaturge +5% Vis Discount attribute when Goggles-upgraded & worn in Helmet slot
 */
@EventBusSubscriber(modid = LootTickets.MODID)
public class SunglassesEventHandler {

    public static final int NIGHT_VISION_DURATION = 400;
    public static final int NIGHT_VISION_REFRESH_THRESHOLD = 300;
    private static final double THAUMATURGE_GOGGLES_VIS_DISCOUNT = 0.05;
    private static final ResourceLocation HELMET_VIS_DISCOUNT_ID =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "chilled_sunglasses_head_vis_discount");

    private static final Set<UUID> WEARING_IN_HELMET = Collections.newSetFromMap(new ConcurrentHashMap<>());

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) {
            return;
        }

        ItemStack headStack = player.getItemBySlot(EquipmentSlot.HEAD);
        boolean inHelmet = headStack.is(ModItems.CHILLED_SUNGLASSES.get());
        UUID uuid = player.getUUID();

        if (inHelmet) {
            WEARING_IN_HELMET.add(uuid);
            ChilledSunglassesItem.ensureThaumaturgeRevealingComponent(headStack);
            SunglassesUpgrades upgrades = ChilledSunglassesItem.getUpgrades(headStack);

            if (upgrades.nightVisionEnabled()) {
                MobEffectInstance existing = player.getEffect(MobEffects.NIGHT_VISION);
                if (existing == null || existing.getDuration() < NIGHT_VISION_REFRESH_THRESHOLD) {
                    player.addEffect(new MobEffectInstance(
                        MobEffects.NIGHT_VISION,
                        NIGHT_VISION_DURATION,
                        0,
                        true,
                        false,
                        true
                    ));
                }
            } else {
                MobEffectInstance existing = player.getEffect(MobEffects.NIGHT_VISION);
                if (existing != null && existing.isAmbient() && !existing.isVisible() && existing.getDuration() <= NIGHT_VISION_DURATION) {
                    player.removeEffect(MobEffects.NIGHT_VISION);
                }
            }

            if (upgrades.blindnessImmunity()) {
                if (player.hasEffect(MobEffects.BLINDNESS)) {
                    player.removeEffect(MobEffects.BLINDNESS);
                }
                if (player.hasEffect(MobEffects.DARKNESS)) {
                    player.removeEffect(MobEffects.DARKNESS);
                }
            }
        } else if (WEARING_IN_HELMET.remove(uuid)) {
            if (!ChilledSunglassesItem.isWearingSunglasses(player)) {
                MobEffectInstance existing = player.getEffect(MobEffects.NIGHT_VISION);
                if (existing != null && existing.isAmbient() && !existing.isVisible() && existing.getDuration() <= NIGHT_VISION_DURATION) {
                    player.removeEffect(MobEffects.NIGHT_VISION);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onItemAttributeModifier(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(ModItems.CHILLED_SUNGLASSES.get())) {
            return;
        }
        if (ChilledSunglassesItem.getUpgrades(stack).gogglesOfRevealing()) {
            BuiltInRegistries.ATTRIBUTE
                .getHolder(ChilledSunglassesItem.THAUMATURGE_VIS_DISCOUNT_ATTRIBUTE_ID)
                .ifPresent(attr -> event.addModifier(
                    attr,
                    new AttributeModifier(HELMET_VIS_DISCOUNT_ID, THAUMATURGE_GOGGLES_VIS_DISCOUNT, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.HEAD
                ));
        }
    }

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
