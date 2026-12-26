package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.network.ModNetworking;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Lectern-style museum block displaying each player's personal per-dimension Loot Ticket Catalog,
 * turn-in controls (Catalog New & Feed Blueprints), discovery Gelatin milestones, and Dimensional
 * Trophy claiming.
 */
public class LootCatalogBlock extends HorizontalDirectionalBlock {

    public static final MapCodec<LootCatalogBlock> CODEC = simpleCodec(LootCatalogBlock::new);

    private static final VoxelShape BASE_SHAPE = Shapes.or(
        Block.box(0.0, 0.0, 0.0, 16.0, 2.0, 16.0),
        Block.box(4.0, 2.0, 4.0, 12.0, 14.0, 12.0),
        Block.box(1.0, 10.0, 1.0, 15.0, 15.5, 15.0)
    );

    public LootCatalogBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return BASE_SHAPE;
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType pathComputationType) {
        return false;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            ModNetworking.sendCatalogToPlayer(serverPlayer);
            level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.7F, 1.0F);
            serverPlayer.openMenu(
                new SimpleMenuProvider(
                    (containerId, playerInventory, p) -> new LootCatalogMenu(
                        containerId, playerInventory, ContainerLevelAccess.create(level, pos)
                    ),
                    Component.translatable("container.loottickets.loot_catalog")
                ),
                buf -> buf.writeBlockPos(pos)
            );
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
