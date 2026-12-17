package com.leclowndu93150.loottickets.item;

import com.leclowndu93150.loottickets.entity.SilklineSpiderEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Infinite-use tossable spider on a fishing line.
 * When thrown while standing on solid ground, launches a miniature 3D spider that trails silk
 * through the air and zips back from the first block it hits to the block the player stood on,
 * spinning a climbable Webshaft bridge behind it.
 */
public class SilklineSlingerItem extends Item {

    public static final int COOLDOWN_TICKS = 200; // 10 seconds (matches Webshaft Weaver)

    public SilklineSlingerItem(Properties properties) {
        super(properties);
    }

    @Override
    public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos clickedPos = context.getClickedPos();
        if (player != null && player.isShiftKeyDown()
                && level.getBlockState(clickedPos).is(com.leclowndu93150.loottickets.registry.ModBlocks.WEBSHAFT.get())) {
            if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
                net.minecraft.server.level.ServerPlayer serverPlayer =
                    player instanceof net.minecraft.server.level.ServerPlayer sp ? sp : null;
                com.leclowndu93150.loottickets.event.WebshaftDigManager.startReelIn(serverLevel, clickedPos, serverPlayer);
            }
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
        return net.minecraft.world.InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand usedHand) {
        ItemStack stack = player.getItemInHand(usedHand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.pass(stack);
        }

        BlockPos anchorPos = resolveStandingAnchor(level, player);
        if (anchorPos == null) {
            if (!level.isClientSide) {
                player.displayClientMessage(
                    Component.translatable("message.loottickets.silkline_slinger.midair")
                        .withStyle(ChatFormatting.YELLOW),
                    true
                );
                level.playSound(null, player.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.45F, 1.25F);
            }
            return InteractionResultHolder.fail(stack);
        }

        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            int cooldown = Math.max(0, com.leclowndu93150.loottickets.Config.silklineCooldownTicks);
            if (cooldown > 0) {
                player.getCooldowns().addCooldown(this, cooldown);
            }

            SilklineSpiderEntity spider = new SilklineSpiderEntity(serverLevel, player, anchorPos);
            spider.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.42F, 0.5F);
            serverLevel.addFreshEntity(spider);

            serverLevel.playSound(null, player.blockPosition(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 0.65F, 0.9F + level.random.nextFloat() * 0.2F);
            serverLevel.playSound(null, player.blockPosition(), SoundEvents.SPIDER_AMBIENT, SoundSource.PLAYERS, 0.45F, 1.65F);
            player.awardStat(Stats.ITEM_USED.get(this));
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /**
     * Resolves the supporting block under the player's feet, or returns {@code null} if midair.
     */
    private static BlockPos resolveStandingAnchor(Level level, Player player) {
        if (!player.onGround()) {
            return null;
        }
        BlockPos onPos = player.getOnPos();
        if (isValidAnchor(level.getBlockState(onPos))) {
            return onPos;
        }
        BlockPos belowFeet = player.blockPosition().below();
        if (isValidAnchor(level.getBlockState(belowFeet))) {
            return belowFeet;
        }
        return null;
    }

    private static boolean isValidAnchor(BlockState state) {
        return !state.isAir() && !state.canBeReplaced();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        String flavor = Component.translatable("item.loottickets.silkline_slinger.flavor").getString();
        for (String line : wrapText(flavor, 42)) {
            tooltipComponents.add(Component.literal(line).withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        }
        String tooltip = Component.translatable("item.loottickets.silkline_slinger.tooltip").getString();
        for (String line : wrapText(tooltip, 50)) {
            tooltipComponents.add(Component.literal(line).withStyle(ChatFormatting.AQUA));
        }
        tooltipComponents.add(Component.translatable(
                "item.loottickets.silkline_slinger.tooltip_detail",
                com.leclowndu93150.loottickets.Config.silklineMaxDistance
            )
            .withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }

    private static List<String> wrapText(String text, int maxLineLength) {
        List<String> lines = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String word : text.split(" ")) {
            if (word.isEmpty()) continue;
            if (!current.isEmpty() && current.length() + 1 + word.length() > maxLineLength) {
                lines.add(current.toString());
                current.setLength(0);
            }
            if (!current.isEmpty()) {
                current.append(' ');
            }
            current.append(word);
        }
        if (!current.isEmpty()) {
            lines.add(current.toString());
        }
        return lines;
    }
}
