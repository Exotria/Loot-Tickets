package com.leclowndu93150.loottickets.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

import java.util.List;

/**
 * Distilled from cursed gear and books in the Enchantment Crucible's secondary curse bar.
 * Currently a drinkable fizzy placeholder pending final curse-soda effects.
 */
public class CursedSodaItem extends Item {

    private static final int DRINK_DURATION = 24;
    private static final DustParticleOptions CURSE_FIZZ_PURPLE =
        new DustParticleOptions(new Vector3f(0.55F, 0.12F, 0.78F), 0.9F);
    private static final DustParticleOptions CURSE_FIZZ_GREEN =
        new DustParticleOptions(new Vector3f(0.28F, 0.88F, 0.35F), 0.85F);

    public CursedSodaItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return DRINK_DURATION;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public SoundEvent getDrinkingSound() {
        return SoundEvents.GENERIC_DRINK;
    }

    @Override
    public SoundEvent getEatingSound() {
        return SoundEvents.GENERIC_DRINK;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof Player player) {
            player.awardStat(Stats.ITEM_USED.get(this));
            if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
                serverLevel.playSound(
                    null, player.blockPosition(),
                    SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS,
                    0.7F, 1.35F + level.random.nextFloat() * 0.2F
                );
                serverLevel.playSound(
                    null, player.blockPosition(),
                    SoundEvents.PLAYER_BURP, SoundSource.PLAYERS,
                    0.5F, 0.85F + level.random.nextFloat() * 0.2F
                );
                double x = player.getX();
                double y = player.getY() + player.getEyeHeight() * 0.85;
                double z = player.getZ();
                serverLevel.sendParticles(CURSE_FIZZ_PURPLE, x, y, z, 10, 0.3, 0.25, 0.3, 0.04);
                serverLevel.sendParticles(CURSE_FIZZ_GREEN, x, y, z, 8, 0.3, 0.25, 0.3, 0.04);
                serverLevel.sendParticles(ParticleTypes.WITCH, x, y, z, 6, 0.25, 0.25, 0.25, 0.02);

                player.displayClientMessage(
                    Component.translatable("message.loottickets.cursed_soda.drink")
                        .withStyle(ChatFormatting.DARK_PURPLE),
                    true
                );
            }
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(
            Component.translatable("item.loottickets.cursed_soda.flavor")
                .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC)
        );
        tooltipComponents.add(
            Component.translatable("item.loottickets.cursed_soda.tooltip")
                .withStyle(ChatFormatting.GRAY)
        );
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
