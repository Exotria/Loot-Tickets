package com.leclowndu93150.loottickets.item;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.component.RechargeableChargeData;
import com.leclowndu93150.loottickets.component.SunglassesUpgrades;
import com.leclowndu93150.loottickets.component.WandUpgrades;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import com.leclowndu93150.loottickets.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Creative/cheats-only testing item that instantly maxes all Ticket Wand and Chilled Sunglasses
 * upgrades on the user (and grants a maxed pair if missing). Intentionally uncraftable.
 */
public class CreativeMaximizerItem extends Item {

    public CreativeMaximizerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand usedHand) {
        ItemStack stack = player.getItemInHand(usedHand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            maximizePlayer(serverPlayer);
            serverPlayer.displayClientMessage(
                Component.translatable("message.loottickets.creative_maximizer.applied")
                    .withStyle(ChatFormatting.LIGHT_PURPLE),
                true
            );
            level.playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
                SoundSource.PLAYERS, 0.7F, 1.25F);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    public static void maximizePlayer(ServerPlayer player) {
        boolean foundWand = false;
        boolean foundGlasses = false;
        int maxCharges = Math.max(16, Config.wandMaxCharges);

        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack invStack = player.getInventory().getItem(i);
            if (invStack.is(ModItems.TICKET_EXTRACTOR.get())) {
                applyMaxWand(invStack, maxCharges);
                foundWand = true;
            } else if (invStack.is(ModItems.CHILLED_SUNGLASSES.get())) {
                ChilledSunglassesItem.setUpgrades(invStack, SunglassesUpgrades.MAXED);
                foundGlasses = true;
            }
        }

        ItemStack equippedGlasses = ChilledSunglassesItem.getEquippedSunglasses(player);
        if (!equippedGlasses.isEmpty()) {
            ChilledSunglassesItem.setUpgrades(equippedGlasses, SunglassesUpgrades.MAXED);
            foundGlasses = true;
        }

        if (!foundWand) {
            ItemStack wand = createMaxedWand();
            if (!player.getInventory().add(wand)) {
                player.drop(wand, false);
            }
        }
        if (!foundGlasses) {
            ItemStack glasses = createMaxedSunglasses();
            if (!player.getInventory().add(glasses)) {
                player.drop(glasses, false);
            }
        }
    }

    public static void applyMaxWand(ItemStack wand, int maxCharges) {
        TicketExtractorItem.setUpgrades(wand, WandUpgrades.MAXED);
        wand.set(ModDataComponents.ITEM_CHARGES.get(), new RechargeableChargeData(maxCharges, 0L));
    }

    public static ItemStack createMaxedWand() {
        ItemStack wand = new ItemStack(ModItems.TICKET_EXTRACTOR.get());
        applyMaxWand(wand, Math.max(16, Config.wandMaxCharges));
        return wand;
    }

    public static ItemStack createMaxedSunglasses() {
        ItemStack glasses = new ItemStack(ModItems.CHILLED_SUNGLASSES.get());
        ChilledSunglassesItem.setUpgrades(glasses, SunglassesUpgrades.MAXED);
        return glasses;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("item.loottickets.creative_maximizer.tooltip")
            .withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltipComponents.add(Component.translatable("item.loottickets.creative_maximizer.creative_only")
            .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
