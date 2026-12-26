package com.leclowndu93150.loottickets.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Wandering Trader Mob Ticket prize: converts an untraded adult Villager into a Wandering Trader.
 * Blocked on villagers that already have trade XP so maxed villagers can never be accidentally wiped.
 */
public class TraderingWandItem extends Item {

    public TraderingWandItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Villager villager)) {
            return InteractionResult.PASS;
        }
        if (player.level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (villager.isBaby()) {
            player.displayClientMessage(
                Component.translatable("message.loottickets.tradering_wand.baby")
                    .withStyle(ChatFormatting.YELLOW),
                true
            );
            return InteractionResult.FAIL;
        }
        if (villager.getVillagerXp() > 0) {
            player.displayClientMessage(
                Component.translatable("message.loottickets.tradering_wand.already_traded")
                    .withStyle(ChatFormatting.RED),
                true
            );
            player.level().playSound(null, villager.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.9F, 1.0F);
            return InteractionResult.FAIL;
        }

        if (player.level() instanceof ServerLevel serverLevel) {
            WanderingTrader trader = EntityType.WANDERING_TRADER.create(serverLevel);
            if (trader == null) {
                return InteractionResult.FAIL;
            }
            trader.moveTo(villager.getX(), villager.getY(), villager.getZ(), villager.getYRot(), villager.getXRot());
            trader.setYHeadRot(villager.getYHeadRot());
            if (villager.hasCustomName()) {
                trader.setCustomName(villager.getCustomName());
                trader.setCustomNameVisible(villager.isCustomNameVisible());
            }
            trader.setDespawnDelay(48000);
            serverLevel.addFreshEntity(trader);
            villager.discard();

            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, trader.getX(), trader.getY() + 1.0, trader.getZ(), 18, 0.4, 0.6, 0.4, 0.1);
            serverLevel.sendParticles(ParticleTypes.ENCHANT, trader.getX(), trader.getY() + 1.1, trader.getZ(), 20, 0.4, 0.5, 0.4, 0.4);
            serverLevel.playSound(null, trader.blockPosition(), SoundEvents.WANDERING_TRADER_YES, SoundSource.NEUTRAL, 1.0F, 1.05F);
            serverLevel.playSound(null, trader.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.3F);

            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
            player.displayClientMessage(
                Component.translatable("message.loottickets.tradering_wand.converted")
                    .withStyle(ChatFormatting.AQUA),
                true
            );
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("item.loottickets.tradering_wand.tooltip")
            .withStyle(ChatFormatting.AQUA));
        tooltipComponents.add(Component.translatable("item.loottickets.tradering_wand.safety")
            .withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
