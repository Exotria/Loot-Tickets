package com.leclowndu93150.loottickets.item;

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
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.ArrayList;
import java.util.List;

/**
 * Expensive midgame Prize Counter reward that deploys a compact, cozy 7x5x7 expedition cabin
 * (bed, crafting table, 2 furnaces, 2 chests, lanterns, door, glass windows) oriented with the
 * front door facing the player. Refuses to deploy if any non-replaceable block would be overwritten,
 * and shows a live 3D placement preview wireframe while held.
 */
public class BaseInABoxItem extends Item {

    public static final int HALF_WIDTH = 3; // rx in [-3..3] -> 7 wide
    public static final int HEIGHT = 5;     // ry in [0..4]  -> 5 tall
    public static final int DEPTH = 7;      // rz in [0..6]  -> 7 deep (rz=0 is front door wall)

    public BaseInABoxItem(Properties properties) {
        super(properties);
    }

    /**
     * Converts a local cabin coordinate (rx in [-3..3], ry in [0..4], rz in [0..6]) into world space
     * where {@code forward} is the player's horizontal look direction (so rz=0 faces the player).
     */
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

    /**
     * Returns all world positions in the 7x5x7 cabin volume currently occupied by non-replaceable blocks.
     */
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
            buildCabin(serverLevel, origin, forward);
            context.getItemInHand().consume(1, player);

            BlockPos center = localToWorld(origin, forward, 0, 2, 3);
            serverLevel.sendParticles(ParticleTypes.CLOUD, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5, 45, 3.0, 1.5, 3.0, 0.06);
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5, 25, 3.0, 1.5, 3.0, 0.05);
            serverLevel.playSound(null, center, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.2F, 0.85F);
            serverLevel.playSound(null, center, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7F, 1.2F);
            player.displayClientMessage(
                Component.translatable("message.loottickets.base_in_a_box.deployed")
                    .withStyle(ChatFormatting.GREEN),
                true
            );
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void buildCabin(ServerLevel level, BlockPos origin, Direction forward) {
        Direction back = forward.getOpposite();
        Direction right = forward.getClockWise();
        Direction left = forward.getCounterClockWise();

        // 1. Floor (ry = 0): cobblestone border + warm oak plank interior
        for (int rz = 0; rz < DEPTH; rz++) {
            for (int rx = -HALF_WIDTH; rx <= HALF_WIDTH; rx++) {
                boolean rim = (rx == -HALF_WIDTH || rx == HALF_WIDTH || rz == 0 || rz == DEPTH - 1);
                place(level, origin, forward, rx, 0, rz, rim
                    ? Blocks.COBBLESTONE.defaultBlockState()
                    : Blocks.OAK_PLANKS.defaultBlockState());
            }
        }

        // 2. Walls & corner logs (ry = 1..3)
        for (int ry = 1; ry <= 3; ry++) {
            for (int rz = 0; rz < DEPTH; rz++) {
                for (int rx = -HALF_WIDTH; rx <= HALF_WIDTH; rx++) {
                    boolean edgeX = (rx == -HALF_WIDTH || rx == HALF_WIDTH);
                    boolean edgeZ = (rz == 0 || rz == DEPTH - 1);
                    if (!edgeX && !edgeZ) {
                        place(level, origin, forward, rx, ry, rz, Blocks.AIR.defaultBlockState());
                        continue;
                    }
                    // Corner pillars
                    if (edgeX && edgeZ) {
                        place(level, origin, forward, rx, ry, rz, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                        continue;
                    }
                    // Doorway gap on front wall (rx=0, rz=0, ry=1..2)
                    if (rz == 0 && rx == 0 && (ry == 1 || ry == 2)) {
                        continue;
                    }
                    // Cozy glass windows at eye level (ry = 2)
                    boolean window = (ry == 2) && (
                        (rz == 0 && Math.abs(rx) == 2)
                            || (rz == DEPTH - 1 && Math.abs(rx) <= 1)
                            || (edgeX && rz >= 2 && rz <= 4)
                    );
                    place(level, origin, forward, rx, ry, rz, window
                        ? Blocks.GLASS.defaultBlockState()
                        : Blocks.OAK_PLANKS.defaultBlockState());
                }
            }
        }

        // 3. Roof (ry = 4): spruce planks interior ceiling + spruce slab outer eaves
        for (int rz = 0; rz < DEPTH; rz++) {
            for (int rx = -HALF_WIDTH; rx <= HALF_WIDTH; rx++) {
                boolean rim = (rx == -HALF_WIDTH || rx == HALF_WIDTH || rz == 0 || rz == DEPTH - 1);
                place(level, origin, forward, rx, 4, rz, rim
                    ? Blocks.SPRUCE_SLAB.defaultBlockState()
                    : Blocks.SPRUCE_PLANKS.defaultBlockState());
            }
        }

        // 4. Front Oak Door facing the player
        BlockState doorLower = Blocks.OAK_DOOR.defaultBlockState()
            .setValue(DoorBlock.FACING, forward)
            .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
        BlockState doorUpper = doorLower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
        place(level, origin, forward, 0, 1, 0, doorLower);
        place(level, origin, forward, 0, 2, 0, doorUpper);

        // 5. Furnishings inside
        // Red Bed (foot at rx=-2, rz=4; head at rx=-2, rz=5)
        BlockState bedFoot = Blocks.RED_BED.defaultBlockState()
            .setValue(BedBlock.FACING, forward)
            .setValue(BedBlock.PART, BedPart.FOOT);
        BlockState bedHead = bedFoot.setValue(BedBlock.PART, BedPart.HEAD);
        place(level, origin, forward, -2, 1, 4, bedFoot);
        place(level, origin, forward, -2, 1, 5, bedHead);

        // Crafting Table + standing Lantern on top
        place(level, origin, forward, 2, 1, 5, Blocks.CRAFTING_TABLE.defaultBlockState());
        place(level, origin, forward, 2, 2, 5, Blocks.LANTERN.defaultBlockState());

        // Two Furnaces along back wall facing inward toward front door
        BlockState furnace = Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, back);
        place(level, origin, forward, 1, 1, 5, furnace);
        place(level, origin, forward, 0, 1, 5, furnace);

        // Two Chests along right wall facing inward (left)
        BlockState chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, left);
        place(level, origin, forward, 2, 1, 3, chest);
        place(level, origin, forward, 2, 1, 2, chest);

        // Center hanging Lantern suspended from ceiling
        place(level, origin, forward, 0, 3, 3, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    private static void place(ServerLevel level, BlockPos origin, Direction forward, int rx, int ry, int rz, BlockState state) {
        level.setBlock(localToWorld(origin, forward, rx, ry, rz), state, 3);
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
