package com.leclowndu93150.loottickets.item;

import com.leclowndu93150.loottickets.event.WebshaftDigManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Unbreakable cave-escape tool that deploys a burrowing spider upward up to 64 blocks,
 * leaving behind a non-sticky climbable Webshaft.
 */
public class WebshaftWeaverItem extends Item {

    public static final int COOLDOWN_TICKS = 200; // 10 seconds

    public WebshaftWeaverItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }

        BlockPos clickedPos = context.getClickedPos();
        BlockState clickedState = level.getBlockState(clickedPos);
        if (player.isShiftKeyDown() && clickedState.is(com.leclowndu93150.loottickets.registry.ModBlocks.WEBSHAFT.get())) {
            if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
                ServerPlayer serverPlayer = player instanceof ServerPlayer sp ? sp : null;
                WebshaftDigManager.startReelIn(serverLevel, clickedPos, serverPlayer);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResult.PASS;
        }

        BlockPos startPos = clickedState.canBeReplaced()
            ? clickedPos
            : clickedPos.relative(context.getClickedFace());

        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            deploySpider(serverLevel, startPos, player);
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand usedHand) {
        ItemStack stack = player.getItemInHand(usedHand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.pass(stack);
        }

        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            deploySpider(serverLevel, player.blockPosition(), player);
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private void deploySpider(ServerLevel level, BlockPos startPos, Player player) {
        int cooldown = Math.max(0, com.leclowndu93150.loottickets.Config.webshaftCooldownTicks);
        if (cooldown > 0) {
            player.getCooldowns().addCooldown(this, cooldown);
        }
        level.playSound(null, startPos, SoundEvents.SPIDER_AMBIENT, SoundSource.PLAYERS, 0.55F, 1.55F);
        level.playSound(null, startPos, SoundEvents.COBWEB_PLACE, SoundSource.PLAYERS, 0.7F, 1.15F);
        ServerPlayer serverPlayer = player instanceof ServerPlayer sp ? sp : null;
        WebshaftDigManager.deploy(level, startPos, serverPlayer);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        String flavor = Component.translatable("item.loottickets.webshaft_weaver.flavor").getString();
        for (String line : wrapText(flavor, 42)) {
            tooltipComponents.add(Component.literal(line).withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        }
        tooltipComponents.add(Component.translatable(
                "item.loottickets.webshaft_weaver.tooltip",
                com.leclowndu93150.loottickets.Config.webshaftMaxHeight
            )
            .withStyle(ChatFormatting.AQUA));
        tooltipComponents.add(Component.translatable("item.loottickets.webshaft_weaver.tooltip_safety")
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
