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
 * Base in a Box v2: unfolds into a compact 3x3x3 A-frame expedition tent with outer-edge canvas
 * walls, openable cloth tent door, integrated vanilla-textured 2-block Red Bed, Crafting Table,
 * working Furnace, and corner Lantern. Breaking any block (or Shift-right-clicking walls/roof/mat)
 * packs the entire tent back up into 1 Base in a Box v2 item and safely drops furnace contents.
 */
public class BaseInABoxV2Item extends Item {

    public static final int HALF_WIDTH = 1; // 3 blocks wide (-1..+1)
    public static final int HEIGHT = 3;     // 3 blocks tall (0..2)
    public static final int DEPTH = 3;      // 3 blocks deep (0..2)

    public BaseInABoxV2Item(Properties properties) {
        super(properties);
    }

    public static BlockPos computeOrigin(BlockPos clickedPos, Direction clickedFace, Level level) {
        BlockState clickedState = level.getBlockState(clickedPos);
        if (clickedState.canBeReplaced()) {
            return clickedPos;
        }
        return clickedPos.relative(clickedFace);
    }

    public static BlockPos localToWorld(BlockPos origin, Direction forward, int rx, int ry, int rz) {
        Direction right = forward.getClockWise();
        return origin.relative(right, rx).relative(forward, rz).above(ry);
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
                    Component.translatable("message.loottickets.base_in_a_box_v2.obstructed", obstructions.size())
                        .withStyle(ChatFormatting.RED),
                    true
                );
                level.playSound(null, origin, SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.9F, 1.0F);
            }
            return InteractionResult.FAIL;
        }

        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            List<BlockPos> placedParts = buildTent(serverLevel, origin, forward);
            context.getItemInHand().consume(1, player);

            BlockPos center = localToWorld(origin, forward, 0, 1, 1);
            serverLevel.sendParticles(ParticleTypes.CLOUD, center.getX() + 0.5, center.getY() + 0.4, center.getZ() + 0.5, 24, 1.2, 0.9, 1.2, 0.04);
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5, 12, 1.0, 0.8, 1.0, 0.05);
            serverLevel.playSound(null, center, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1.1F, 0.95F);
            serverLevel.playSound(null, center, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.9F, 1.1F);
            player.displayClientMessage(
                Component.translatable("message.loottickets.base_in_a_box_v2.deployed")
                    .withStyle(ChatFormatting.GREEN),
                true
            );
            // Make sure part list was registered (already set inside buildTent)
            if (placedParts.isEmpty()) {
                return InteractionResult.FAIL;
            }
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static List<BlockPos> buildTent(ServerLevel level, BlockPos origin, Direction forward) {
        List<BlockPos> parts = new ArrayList<>();

        BlockPos corePos = localToWorld(origin, forward, 0, 0, 1);
        BlockPos furnacePos = localToWorld(origin, forward, 1, 0, 2);

        BlockState coreState = ModBlocks.TENT_CORE.get().defaultBlockState()
            .setValue(TentCoreBlock.FACING, forward)
            .setValue(TentCoreBlock.LIT, false);
        level.setBlock(corePos, coreState, 3);

        // --- Layer ry = 0 (Ground: continuous 3x3 tarp, door, corners, sleeping bag, crafting table, furnace) ---
        parts.add(placePart(level, origin, forward, -1, 0, 0, TentPartBlock.PartRole.CORNER_FL_LOWER));
        parts.add(placePart(level, origin, forward,  0, 0, 0, TentPartBlock.PartRole.DOOR_LOWER_CLOSED));
        parts.add(placePart(level, origin, forward,  1, 0, 0, TentPartBlock.PartRole.CORNER_FR_LOWER));

        parts.add(placePart(level, origin, forward, -1, 0, 1, TentPartBlock.PartRole.BED_FOOT));
        // (0, 0, 1) is TENT_CORE floor mat & furnace block entity
        parts.add(placePart(level, origin, forward,  1, 0, 1, TentPartBlock.PartRole.CRAFTING));

        parts.add(placePart(level, origin, forward, -1, 0, 2, TentPartBlock.PartRole.BED_HEAD));
        parts.add(placePart(level, origin, forward,  0, 0, 2, TentPartBlock.PartRole.WALL_BACK_LOWER));
        parts.add(placePart(level, origin, forward,  1, 0, 2, TentPartBlock.PartRole.FURNACE));

        // --- Layer ry = 1 (Walls, upper cloth door, far-corner lantern) ---
        parts.add(placePart(level, origin, forward, -1, 1, 0, TentPartBlock.PartRole.CORNER_FL));
        parts.add(placePart(level, origin, forward,  0, 1, 0, TentPartBlock.PartRole.DOOR_UPPER_CLOSED));
        parts.add(placePart(level, origin, forward,  1, 1, 0, TentPartBlock.PartRole.CORNER_FR));

        parts.add(placePart(level, origin, forward, -1, 1, 1, TentPartBlock.PartRole.WALL_LEFT));
        // (0, 1, 1) stays open air to walk inside!
        parts.add(placePart(level, origin, forward,  1, 1, 1, TentPartBlock.PartRole.WALL_RIGHT));

        parts.add(placePart(level, origin, forward, -1, 1, 2, TentPartBlock.PartRole.CORNER_BL));
        parts.add(placePart(level, origin, forward,  0, 1, 2, TentPartBlock.PartRole.WALL_BACK));
        parts.add(placePart(level, origin, forward,  1, 1, 2, TentPartBlock.PartRole.CORNER_BR_LANTERN));

        // --- Layer ry = 2 (Pitched A-Frame Tent Roof + Gables + Ridgepole) ---
        parts.add(placePart(level, origin, forward, -1, 2, 0, TentPartBlock.PartRole.ROOF_LEFT_FRONT));
        parts.add(placePart(level, origin, forward,  0, 2, 0, TentPartBlock.PartRole.ROOF_RIDGE_FRONT));
        parts.add(placePart(level, origin, forward,  1, 2, 0, TentPartBlock.PartRole.ROOF_RIGHT_FRONT));

        parts.add(placePart(level, origin, forward, -1, 2, 1, TentPartBlock.PartRole.ROOF_LEFT_MID));
        parts.add(placePart(level, origin, forward,  0, 2, 1, TentPartBlock.PartRole.ROOF_RIDGE_MID));
        parts.add(placePart(level, origin, forward,  1, 2, 1, TentPartBlock.PartRole.ROOF_RIGHT_MID));

        parts.add(placePart(level, origin, forward, -1, 2, 2, TentPartBlock.PartRole.ROOF_LEFT_BACK));
        parts.add(placePart(level, origin, forward,  0, 2, 2, TentPartBlock.PartRole.ROOF_RIDGE_BACK));
        parts.add(placePart(level, origin, forward,  1, 2, 2, TentPartBlock.PartRole.ROOF_RIGHT_BACK));

        if (level.getBlockEntity(corePos) instanceof TentCoreBlockEntity core) {
            core.setStructureData(parts, furnacePos);
        }
        return parts;
    }

    private static BlockPos placePart(
        ServerLevel level, BlockPos origin, Direction forward,
        int rx, int ry, int rz, TentPartBlock.PartRole role
    ) {
        BlockPos pos = localToWorld(origin, forward, rx, ry, rz);
        BlockState state = ModBlocks.TENT_PART.get().defaultBlockState()
            .setValue(TentPartBlock.ROLE, role)
            .setValue(TentPartBlock.FACING, forward);
        level.setBlock(pos, state, 3);
        return pos.immutable();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("item.loottickets.base_in_a_box_v2.tooltip")
            .withStyle(ChatFormatting.AQUA));
        tooltipComponents.add(Component.translatable("item.loottickets.base_in_a_box_v2.contents")
            .withStyle(ChatFormatting.GRAY));
        tooltipComponents.add(Component.translatable("item.loottickets.base_in_a_box_v2.safety")
            .withStyle(ChatFormatting.GREEN));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
