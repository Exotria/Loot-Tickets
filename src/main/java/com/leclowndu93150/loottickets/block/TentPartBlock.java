package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.registry.ModBlocks;
import com.leclowndu93150.loottickets.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Compact modular part of a deployed Base in a Box v2 3x3x3 unfolding tent:
 * canvas walls, lit roof canopy, compact crafting bench, camp supply chest, and camp bedroll.
 * Breaking any part neatly folds the entire tent back into a single Base in a Box item.
 */
public class TentPartBlock extends Block {

    public enum PartRole implements StringRepresentable {
        CANOPY_WALL("canopy_wall"),
        CANOPY_ROOF("canopy_roof"),
        CRAFTING("crafting"),
        CHEST("chest"),
        BEDROLL("bedroll");

        private final String name;

        PartRole(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }
    }

    public static final EnumProperty<PartRole> ROLE = EnumProperty.create("role", PartRole.class);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    private static final VoxelShape SHAPE_CRAFTING = Block.box(1.0, 0.0, 1.0, 15.0, 12.0, 15.0);
    private static final VoxelShape SHAPE_CHEST = Block.box(2.0, 0.0, 2.0, 14.0, 11.0, 14.0);
    private static final VoxelShape SHAPE_BEDROLL = Block.box(1.0, 0.0, 1.0, 15.0, 5.0, 15.0);
    private static final VoxelShape SHAPE_ROOF = Block.box(0.0, 0.0, 0.0, 16.0, 6.0, 16.0);
    private static final VoxelShape SHAPE_WALL_NS = Block.box(0.0, 0.0, 6.0, 16.0, 16.0, 10.0);
    private static final VoxelShape SHAPE_WALL_EW = Block.box(6.0, 0.0, 0.0, 10.0, 16.0, 16.0);

    public TentPartBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(ROLE, PartRole.CANOPY_WALL)
            .setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ROLE, FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(ROLE)) {
            case CRAFTING -> SHAPE_CRAFTING;
            case CHEST -> SHAPE_CHEST;
            case BEDROLL -> SHAPE_BEDROLL;
            case CANOPY_ROOF -> SHAPE_ROOF;
            case CANOPY_WALL -> state.getValue(FACING).getAxis() == Direction.Axis.Z ? SHAPE_WALL_NS : SHAPE_WALL_EW;
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        PartRole role = state.getValue(ROLE);
        if (role == PartRole.CRAFTING) {
            if (!level.isClientSide) {
                player.openMenu(new SimpleMenuProvider(
                    (id, inv, p) -> new CraftingMenu(id, inv, ContainerLevelAccess.create(level, pos)) {
                        @Override
                        public boolean stillValid(Player checkPlayer) {
                            return level.getBlockState(pos).is(ModBlocks.TENT_PART.get());
                        }
                    },
                    Component.translatable("container.crafting")
                ));
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (role == PartRole.CHEST) {
            if (!level.isClientSide) {
                TentCoreBlockEntity core = TentCoreBlockEntity.findNearestCore(level, pos);
                if (core != null) {
                    player.openMenu(core);
                    level.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.5F, 1.15F);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (role == PartRole.BEDROLL) {
            if (!level.isClientSide && player instanceof ServerPlayer serverPlayer && level instanceof ServerLevel serverLevel) {
                serverPlayer.setRespawnPosition(level.dimension(), pos.above(), player.getYRot(), false, true);
                if (serverLevel.dimension() == Level.OVERWORLD && (serverLevel.isNight() || serverLevel.isThundering())) {
                    // Rest cleanly through the night without needing a 2-block vanilla BedBlock
                    long dayTime = serverLevel.getDayTime();
                    long nextMorning = ((dayTime / 24000L) + 1L) * 24000L;
                    serverLevel.setDayTime(nextMorning);
                    serverLevel.setWeatherParameters(6000, 0, false, false);
                    serverLevel.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.8F, 1.0F);
                    serverPlayer.displayClientMessage(
                        Component.translatable("message.loottickets.tent.rested")
                            .withStyle(ChatFormatting.GREEN),
                        true
                    );
                } else {
                    serverPlayer.displayClientMessage(
                        Component.translatable("message.loottickets.tent.respawn_set")
                            .withStyle(ChatFormatting.AQUA),
                        true
                    );
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // Shift-right-click any wall/roof panel to fold the tent neatly
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                TentCoreBlockEntity core = TentCoreBlockEntity.findNearestCore(level, pos);
                if (core != null) {
                    core.foldTent(level);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        return InteractionResult.PASS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            TentCoreBlockEntity core = TentCoreBlockEntity.findNearestCore(level, pos);
            if (core != null && !core.isFolding()) {
                core.foldTent(level);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return new ItemStack(ModItems.BASE_IN_A_BOX.get());
    }
}
