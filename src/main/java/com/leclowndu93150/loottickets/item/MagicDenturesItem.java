package com.leclowndu93150.loottickets.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.Foods;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Witch Mob Ticket prize: wind-up clacking teeth arcade toy pre-loaded with mushroom stew.
 * Automatically consumes one denture straight from your inventory whenever you're hungry enough
 * for a full bowl of mushroom stew (no eating animation, great for boss fights!).
 */
public class MagicDenturesItem extends Item {

    private static final int AUTO_EAT_HUNGER_THRESHOLD = 14; // Missing >= 6 hunger (full mushroom stew)
    private static final int COOLDOWN_TICKS = 20;

    public MagicDenturesItem(Properties properties) {
        super(properties);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        if (level.isClientSide || stack.isEmpty() || !(entity instanceof Player player)) {
            return;
        }
        if (!player.isAlive() || player.isCreative() || player.isSpectator()) {
            return;
        }
        if (player.getCooldowns().isOnCooldown(this)) {
            return;
        }
        if (player.getFoodData().getFoodLevel() <= AUTO_EAT_HUNGER_THRESHOLD) {
            chompStew(level, player, stack);
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.canEat(false)) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide && !player.getCooldowns().isOnCooldown(this)) {
            chompStew(level, player, stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private void chompStew(Level level, Player player, ItemStack stack) {
        player.getFoodData().eat(Foods.MUSHROOM_STEW);
        player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        level.playSound(null, player.blockPosition(), SoundEvents.SKELETON_AMBIENT, SoundSource.PLAYERS, 0.5F, 1.85F);
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.45F, 1.15F);
        player.displayClientMessage(
            Component.translatable("message.loottickets.magic_dentures.chomp")
                .withStyle(ChatFormatting.LIGHT_PURPLE),
            true
        );
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("item.loottickets.magic_dentures.tooltip")
            .withStyle(ChatFormatting.AQUA));
        tooltipComponents.add(Component.translatable("item.loottickets.magic_dentures.flavor")
            .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
