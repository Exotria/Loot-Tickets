package com.leclowndu93150.loottickets.item;

import com.leclowndu93150.loottickets.component.SunglassesUpgrades;
import com.leclowndu93150.loottickets.event.CuriosHelper;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.fml.ModList;

import java.util.List;
import java.util.function.Predicate;

public class ChilledSunglassesItem extends Item {

    public static final ResourceLocation THAUMATURGE_GOGGLES_ITEM_ID =
        ResourceLocation.fromNamespaceAndPath("thaumaturge", "goggles_revealing");
    public static final ResourceLocation THAUMATURGE_GOGGLES_UPGRADE_COMPONENT_ID =
        ResourceLocation.fromNamespaceAndPath("thaumaturge", "goggles_upgrade");
    public static final ResourceLocation THAUMATURGE_VIS_DISCOUNT_ATTRIBUTE_ID =
        ResourceLocation.fromNamespaceAndPath("thaumaturge", "vis_discount");

    public ChilledSunglassesItem(Properties properties) {
        super(properties);
    }

    public static SunglassesUpgrades getUpgrades(ItemStack stack) {
        SunglassesUpgrades upgrades = stack.get(ModDataComponents.SUNGLASSES_UPGRADES.get());
        return upgrades != null ? upgrades : SunglassesUpgrades.EMPTY;
    }

    public static void setUpgrades(ItemStack stack, SunglassesUpgrades upgrades) {
        if (upgrades == null || !upgrades.hasAny()) {
            stack.remove(ModDataComponents.SUNGLASSES_UPGRADES.get());
            return;
        }
        stack.set(ModDataComponents.SUNGLASSES_UPGRADES.get(), upgrades);
        if (upgrades.gogglesOfRevealing()) {
            ensureThaumaturgeRevealingComponent(stack);
        }
    }

    /**
     * Dynamically attaches Thaumaturge's {@code thaumaturge:goggles_upgrade} (Unit) data component
     * when Thaumaturge is installed, so Thaumaturge's GogglesAccess natively recognizes these
     * sunglasses in a Curios slot without requiring a compile-time dependency.
     */
    @SuppressWarnings("unchecked")
    public static void ensureThaumaturgeRevealingComponent(ItemStack stack) {
        if (!getUpgrades(stack).gogglesOfRevealing()) {
            return;
        }
        BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(THAUMATURGE_GOGGLES_UPGRADE_COMPONENT_ID).ifPresent(type -> {
            if (!stack.has(type)) {
                try {
                    stack.set((DataComponentType<Unit>) type, Unit.INSTANCE);
                } catch (ClassCastException ignored) {
                }
            }
        });
    }

    public static boolean hasEquippedUpgrade(LivingEntity entity, Predicate<SunglassesUpgrades> predicate) {
        if (entity == null || !ModList.get().isLoaded("curios")) {
            return false;
        }
        return CuriosHelper.hasEquippedSunglassesUpgrade(entity, predicate);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return getUpgrades(stack).hasAny() || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("item.loottickets.chilled_sunglasses.tooltip")
            .withStyle(ChatFormatting.AQUA));
        tooltipComponents.add(Component.translatable("item.loottickets.chilled_sunglasses.flavor")
            .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));

        SunglassesUpgrades upgrades = getUpgrades(stack);
        if (upgrades.hasAny()) {
            tooltipComponents.add(Component.translatable("item.loottickets.chilled_sunglasses.upgrades_header")
                .withStyle(ChatFormatting.GRAY));
            if (upgrades.blindnessImmunity()) {
                tooltipComponents.add(Component.translatable("item.loottickets.chilled_sunglasses.upgrade.blindness_immunity")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            if (upgrades.gogglesOfRevealing()) {
                tooltipComponents.add(Component.translatable("item.loottickets.chilled_sunglasses.upgrade.goggles_of_revealing")
                    .withStyle(ChatFormatting.YELLOW));
            }
            if (upgrades.clearUnderwater()) {
                tooltipComponents.add(Component.translatable("item.loottickets.chilled_sunglasses.upgrade.clear_underwater")
                    .withStyle(ChatFormatting.DARK_AQUA));
            }
            if (upgrades.clearLava()) {
                tooltipComponents.add(Component.translatable("item.loottickets.chilled_sunglasses.upgrade.clear_lava")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (upgrades.mobOutlines()) {
                tooltipComponents.add(Component.translatable("item.loottickets.chilled_sunglasses.upgrade.mob_outlines")
                    .withStyle(ChatFormatting.DARK_PURPLE));
            }
        }

        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
