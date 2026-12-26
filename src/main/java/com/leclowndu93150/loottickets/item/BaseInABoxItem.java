package com.leclowndu93150.loottickets.item;

import com.leclowndu93150.loottickets.block.TentCoreBlock;
import com.leclowndu93150.loottickets.block.TentCoreBlockEntity;
import com.leclowndu93150.loottickets.block.TentPartBlock;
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
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Base in a Box v2: unfolds into a compact, cozy 3x3x3 expedition tent containing built-in
 * compact versions of a crafting table, 27-slot chest, bedroll, and softly lit canvas roof.
 * Break any part (or Shift-right-click the mat/walls) to fold the whole tent cleanly back up.
 */
public class BaseInABoxItem extends Item {

    public static final int HALF_WIDTH = 1; // rx in [-1..1] -> 3 wide
    public static final int HEIGHT = 3;     // ry in [0..2]  -> 3 tall
    public static final int DEPTH = 3;      // rz in [0..2]  -> 3 deep (rz=0 is open entrance)

    public BaseInABoxItem(Properties properties) {
        super(properties);
    }

    public static BlockPos localToWorld(BlockPos origin, Direction forward, int rx, int ry, int rz) {
        Direction right = forward.getClockWise();
        return origin.relative(forward, rz).relative(right, rx).above(ry);
    }

    public static BlockPos computeOrigin(BlockPos clickedPos, Direction clickedFace, Level level) {
        BlockState clickedState = level.getBlockState(clickedPos);
        if (clickedState.canBeReplaced()) {
            return clickedPos.immutable();
        }
        return clickedPos.relative(clickedFace).immutable();
    }

    public static List<BlockPos> findObstructions(Level level, BlockPos origin, Direction forward) {
        List<BlockPos> blocked = new ArrayList<>();
        for (int ry = 0; ry < HEIGHT; ry++) {
            for (int rz = 0; rz < DEPTH; rz++) {
                for (int rx = -HALF_WIDTH; rx <= HALF_WIDTH; rx++) {
                    BlockPos pos = localToWorld(origin, forward, rx, ry, rz);
                    if (!level.isInWorldBounds(pos)) {
                        blocked.add(pos);
                        continue;
                    }
                    BlockState existing = level.getBlockState(pos);
                    if (!existing.isAir() && !existing.canBeReplaced()) {
                        blocked.add(pos);
                    }
                }
            }
        }
        return blocked;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        Direction forward = player.getDirection();
        BlockPos origin = computeOrigin(context.getClickedPos(), context.getClickedFace(), level);
        List<BlockPos> obstructions = findObstructions(level, origin, forward);

        if (!obstructions.isEmpty()) {
            if (!level.isClientSide) {
                player.displayClientMessage(
                    Component.translatable("message.loottickets.base_in_a_box.obstructed", obstructions.size())
                        .withStyle(ChatFormatting.RED),
                    true
                );
                level.playSound(null, origin, SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.9F, 1.0F);
            }
            return InteractionResult.FAIL;
        }

        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            buildTent(serverLevel, origin, forward);
            context.getItemInHand().consume(1, player);

            BlockPos center = localToWorld(origin, forward, 0, 1, 1);
            serverLevel.sendParticles(ParticleTypes.CLOUD, center.getX() + 0.5, center.getY() + 0.2, center.getZ() + 0.5, 28, 1.2, 0.8, 1.2, 0.05);
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, center.getX() + 0.5, center.getY() + 0.4, center.getZ() + 0.5, 14, 1.1, 0.6, 1.1, 0.04);
            serverLevel.playSound(null, center, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1.1F, 0.95F);
            serverLevel.playSound(null, center, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.55F, 1.25F);
            player.displayClientMessage(
                Component.translatable("message.loottickets.base_in_a_box.deployed")
                    .withStyle(ChatFormatting.GREEN),
                true
            );
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void buildTent(ServerLevel level, BlockPos origin, Direction forward) {
        Direction right = forward.getClockWise();
        Direction left = forward.getCounterClockWise();
        BlockState partBase = ModBlocks.TENT_PART.get().defaultBlockState();

        // Floor layer (ry = 0):
        // Center (0, 0, 1): TentCoreBlock anchor mat & 27-slot storage owner
        BlockPos corePos = localToWorld(origin, forward, 0, 0, 1);
        level.setBlock(corePos, ModBlocks.TENT_CORE.get().defaultBlockState().setValue(TentCoreBlock.FACING, forward), 3);
        if (level.getBlockEntity(corePos) instanceof TentCoreBlockEntity coreBe) {
            coreBe.setTentForward(forward);
        }

        // Left side: cozy compact camp bedroll (-1, 0, 2) & (-1, 0, 1)
        level.setBlock(localToWorld(origin, forward, -1, 0, 2), partBase.setValue(TentPartBlock.ROLE, TentPartBlock.PartRole.BEDROLL).setValue(TentPartBlock.FACING, forward), 3);
        level.setBlock(localToWorld(origin, forward, -1, 0, 1), partBase.setValue(TentPartBlock.ROLE, TentPartBlock.PartRole.BEDROLL).setValue(TentPartBlock.FACING, forward), 3);

        // Right side: compact crafting bench (1, 0, 2) & compact camp chest (1, 0, 1)
        level.setBlock(localToWorld(origin, forward, 1, 0, 2), partBase.setValue(TentPartBlock.ROLE, TentPartBlock.PartRole.CRAFTING).setValue(TentPartBlock.FACING, left), 3);
        level.setBlock(localToWorld(origin, forward, 1, 0, 1), partBase.setValue(TentPartBlock.ROLE, TentPartBlock.PartRole.CHEST).setValue(TentPartBlock.FACING, left), 3);

        // Mid walls (ry = 1): open front entrance at rz=0, cozy canvas walls on left, right, and back
        level.setBlock(localToWorld(origin, forward, -1, 1, 1), partBase.setValue(TentPartBlock.ROLE, TentPartBlock.PartRole.CANOPY_WALL).setValue(TentPartBlock.FACING, right), 3);
        level.setBlock(localToWorld(origin, forward, -1, 1, 2), partBase.setValue(TentPartBlock.ROLE, TentPartBlock.PartRole.CANOPY_WALL).setValue(TentPartBlock.FACING, right), 3);
        level.setBlock(localToWorld(origin, forward, 1, 1, 1), partBase.setValue(TentPartBlock.ROLE, TentPartBlock.PartRole.CANOPY_WALL).setValue(TentPartBlock.FACING, left), 3);
        level.setBlock(localToWorld(origin, forward, 1, 1, 2), partBase.setValue(TentPartBlock.ROLE, TentPartBlock.PartRole.CANOPY_WALL).setValue(TentPartBlock.FACING, left), 3);
        level.setBlock(localToWorld(origin, forward, 0, 1, 2), partBase.setValue(TentPartBlock.ROLE, TentPartBlock.PartRole.CANOPY_WALL).setValue(TentPartBlock.FACING, forward.getOpposite()), 3);

        // Roof canopy (ry = 2): softly lit canvas tent canopy across the 3x3 top
        for (int rz = 0; rz < DEPTH; rz++) {
            for (int rx = -HALF_WIDTH; rx <= HALF_WIDTH; rx++) {
                level.setBlock(
                    localToWorld(origin, forward, rx, 2, rz),
                    partBase.setValue(TentPartBlock.ROLE, TentPartBlock.PartRole.CANOPY_ROOF).setValue(TentPartBlock.FACING, forward),
                    3
                );
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("item.loottickets.base_in_a_box.tooltip")
            .withStyle(ChatFormatting.AQUA));
        tooltipComponents.add(Component.translatable("item.loottickets.base_in_a_box.contents")
            .withStyle(ChatFormatting.GRAY));
        tooltipComponents.add(Component.translatable("item.loottickets.base_in_a_box.safety")
            .withStyle(ChatFormatting.GREEN));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
