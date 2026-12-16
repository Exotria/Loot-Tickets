package com.leclowndu93150.loottickets.item;

import com.leclowndu93150.loottickets.block.GlowberrySplotchBlock;
import com.leclowndu93150.loottickets.registry.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

import java.util.List;

public class EndlessGlowberryTorchItem extends Item {

    public EndlessGlowberryTorchItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos clickedPos = context.getClickedPos();
        Direction clickedFace = context.getClickedFace();
        BlockPlaceContext placeContext = new BlockPlaceContext(context);

        GlowberrySplotchBlock splotchBlock = ModBlocks.GLOWBERRY_SPLOTCH.get();
        BlockState clickedState = level.getBlockState(clickedPos);

        BlockPos placePos;
        BlockState newState = null;

        if (clickedState.canBeReplaced(placeContext) && !clickedState.is(splotchBlock)) {
            placePos = clickedPos;
            newState = splotchBlock.getStateForPlacement(placeContext);
        } else {
            placePos = clickedPos.relative(clickedFace);
            BlockState existingState = level.getBlockState(placePos);
            if (existingState.is(splotchBlock) || existingState.canBeReplaced(placeContext)) {
                newState = splotchBlock.getStateForPlacement(existingState, level, placePos, clickedFace.getOpposite());
            }
            if (newState == null && clickedState.is(splotchBlock)) {
                placePos = clickedPos;
                newState = splotchBlock.getStateForPlacement(placeContext);
            }
        }

        if (newState == null) {
            return InteractionResult.PASS;
        }

        if (player != null && !player.mayUseItemAt(placePos, clickedFace, context.getItemInHand())) {
            return InteractionResult.FAIL;
        }

        if (!level.isClientSide) {
            level.setBlock(placePos, newState, Block.UPDATE_ALL_IMMEDIATE);
            level.playSound(
                null, placePos,
                SoundEvents.CAVE_VINES_PLACE, SoundSource.BLOCKS,
                0.85F, 1.05F + level.random.nextFloat() * 0.25F
            );
            level.gameEvent(player, GameEvent.BLOCK_PLACE, placePos);

            if (level instanceof ServerLevel serverLevel) {
                double px = placePos.getX() + 0.5 - clickedFace.getStepX() * 0.35;
                double py = placePos.getY() + 0.5 - clickedFace.getStepY() * 0.35;
                double pz = placePos.getZ() + 0.5 - clickedFace.getStepZ() * 0.35;
                serverLevel.sendParticles(ParticleTypes.GLOW, px, py, pz, 5, 0.16, 0.16, 0.16, 0.02);
            }
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        String flavor = Component.translatable("item.loottickets.endless_glowberry_torch.flavor").getString();
        for (String line : wrapText(flavor, 42)) {
            tooltipComponents.add(Component.literal(line).withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        }
        tooltipComponents.add(Component.translatable("item.loottickets.endless_glowberry_torch.tooltip")
            .withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }

    private static List<String> wrapText(String text, int maxLineLength) {
        List<String> lines = new java.util.ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String word : text.split(" ")) {
            if (word.isEmpty()) {
                continue;
            }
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
