package com.leclowndu93150.loottickets.item;

import com.leclowndu93150.loottickets.component.SunglassesUpgrades;
import com.leclowndu93150.loottickets.event.CuriosHelper;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import com.leclowndu93150.loottickets.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

import java.util.List;
import java.util.function.Predicate;

public class ChilledSunglassesItem extends Item implements Equipable {

    public static final ResourceLocation THAUMATURGE_GOGGLES_ITEM_ID =
        ResourceLocation.fromNamespaceAndPath("thaumaturge", "goggles_revealing");
    public static final ResourceLocation THAUMATURGE_GOGGLES_UPGRADE_COMPONENT_ID =
        ResourceLocation.fromNamespaceAndPath("thaumaturge", "goggles_upgrade");
    public static final ResourceLocation THAUMATURGE_VIS_DISCOUNT_ATTRIBUTE_ID =
        ResourceLocation.fromNamespaceAndPath("thaumaturge", "vis_discount");

    public ChilledSunglassesItem(Properties properties) {
        super(properties);
    }

    @Override
    public EquipmentSlot getEquipmentSlot() {
        return EquipmentSlot.HEAD;
    }

    @Override
    public Holder<SoundEvent> getEquipSound() {
        return Holder.direct(SoundEvents.AMETHYST_BLOCK_CHIME);
    }

    @Override
    public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
        Player player = context.getPlayer();
        if (player != null && tryToggleEchoSight(context.getLevel(), player, context.getItemInHand())) {
            return net.minecraft.world.InteractionResult.sidedSuccess(context.getLevel().isClientSide);
        }
        return super.useOn(context);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand usedHand) {
        ItemStack stack = player.getItemInHand(usedHand);
        if (tryToggleEchoSight(level, player, stack)) {
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        // When Curios is installed, Curios handles right-click equipping into the head Curio slot.
        // Without Curios, right-click equips directly into the vanilla Helmet slot!
        if (!ModList.get().isLoaded("curios")) {
            return this.swapWithEquipmentSlot(this, level, player, usedHand);
        }
        return super.use(level, player, usedHand);
    }

    private static boolean tryToggleEchoSight(Level level, Player player, ItemStack stack) {
        if (!player.isShiftKeyDown()) {
            return false;
        }
        SunglassesUpgrades upgrades = getUpgrades(stack);
        if (!upgrades.mobOutlines()) {
            return false;
        }
        if (!level.isClientSide) {
            SunglassesUpgrades updated = upgrades.toggleMobOutlines();
            setUpgrades(stack, updated);
            boolean nowOn = updated.mobOutlinesEnabled();
            player.displayClientMessage(
                Component.translatable(nowOn
                        ? "message.loottickets.sunglasses.echo_sight_on"
                        : "message.loottickets.sunglasses.echo_sight_off")
                    .withStyle(nowOn ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY),
                true
            );
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                net.minecraft.sounds.SoundSource.PLAYERS, 0.55F, nowOn ? 1.35F : 0.75F);
        }
        return true;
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
     * sunglasses in either the Curios head slot or vanilla Helmet slot without a compile-time dependency.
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

    public static boolean isWearingSunglasses(LivingEntity entity) {
        if (entity == null) {
            return false;
        }
        if (entity.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.CHILLED_SUNGLASSES.get())) {
            return true;
        }
        return ModList.get().isLoaded("curios") && CuriosHelper.hasEquippedSunglasses(entity);
    }

    public static boolean hasEquippedUpgrade(LivingEntity entity, Predicate<SunglassesUpgrades> predicate) {
        if (entity == null) {
            return false;
        }
        ItemStack headStack = entity.getItemBySlot(EquipmentSlot.HEAD);
        if (headStack.is(ModItems.CHILLED_SUNGLASSES.get()) && predicate.test(getUpgrades(headStack))) {
            return true;
        }
        if (!ModList.get().isLoaded("curios")) {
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
                boolean enabled = upgrades.mobOutlinesEnabled();
                tooltipComponents.add(Component.translatable("item.loottickets.chilled_sunglasses.upgrade.mob_outlines")
                    .withStyle(ChatFormatting.DARK_PURPLE)
                    .append(Component.literal(enabled ? " [ON]" : " [OFF]")
                        .withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED)));
                tooltipComponents.add(Component.translatable("item.loottickets.chilled_sunglasses.echo_sight_toggle_hint")
                    .withStyle(ChatFormatting.GRAY));
            }
        }

        if (!ModList.get().isLoaded("curios")) {
            tooltipComponents.add(Component.translatable("tooltip.loottickets.curios_missing.sunglasses")
                .withStyle(ChatFormatting.YELLOW));
        }

        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
