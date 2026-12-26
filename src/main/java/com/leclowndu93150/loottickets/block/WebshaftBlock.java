package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.event.WebshaftDigManager;
import com.leclowndu93150.loottickets.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

/**
 * Non-sticky climbable woven-silk scaffolding left behind by the Webshaft Weaver and Silkline Slinger.
 * Acts like scaffolding (climbable via #minecraft:climbable, standable on top, sneak to descend)
 * without slowing players, without cascading collapse when broken, drops nothing, and naturally
 * decays after a configurable duration (default 2 minutes) with visible fraying stages.
 */
public class WebshaftBlock extends Block implements SimpleWaterloggedBlock {

    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    /** 0 = fresh, 1 = fraying (~30% life left), 2 = critical (~10% life left, about to vanish). */
    public static final IntegerProperty DECAY = IntegerProperty.create("decay", 0, 2);

    private static final VoxelShape TOP_STAND_SHAPE = Block.box(0.0, 14.0, 0.0, 16.0, 16.0, 16.0);
    private static final DustParticleOptions FRAY_SILK_DUST =
        new DustParticleOptions(new Vector3f(0.86F, 0.90F, 0.92F), 0.70F);
    private static final DustParticleOptions CRITICAL_SILK_DUST =
        new DustParticleOptions(new Vector3f(0.92F, 0.68F, 0.32F), 0.85F);

    public WebshaftBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(WATERLOGGED, false)
            .setValue(DECAY, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATERLOGGED, DECAY);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        FluidState fluidState = context.getLevel().getFluidState(context.getClickedPos());
        return this.defaultBlockState()
            .setValue(WATERLOGGED, fluidState.getType() == Fluids.WATER)
            .setValue(DECAY, 0);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !oldState.is(this)) {
            int decaySeconds = Config.webshaftDecaySeconds;
            if (decaySeconds > 0 && state.getValue(DECAY) == 0) {
                int totalTicks = decaySeconds * 20;
                int stage0Ticks = Math.max(20, Math.round(totalTicks * 0.70F)) + level.random.nextInt(21);
                level.scheduleTick(pos, this, stage0Ticks);
            }
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int decaySeconds = Config.webshaftDecaySeconds;
        if (decaySeconds <= 0) {
            return;
        }
        int totalTicks = decaySeconds * 20;
        int decay = state.getValue(DECAY);

        if (decay == 0) {
            level.setBlock(pos, state.setValue(DECAY, 1), Block.UPDATE_ALL);
            int stage1Ticks = Math.max(20, Math.round(totalTicks * 0.20F)) + random.nextInt(11);
            level.scheduleTick(pos, this, stage1Ticks);
        } else if (decay == 1) {
            level.setBlock(pos, state.setValue(DECAY, 2), Block.UPDATE_ALL);
            int stage2Ticks = Math.max(20, Math.round(totalTicks * 0.10F)) + random.nextInt(11);
            level.scheduleTick(pos, this, stage2Ticks);
            level.playSound(null, pos, SoundEvents.COBWEB_BREAK, SoundSource.BLOCKS, 0.30F, 1.45F);
            level.sendParticles(
                CRITICAL_SILK_DUST,
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                5, 0.28, 0.28, 0.28, 0.02
            );
        } else {
            BlockState replacement = state.getValue(WATERLOGGED)
                ? Blocks.WATER.defaultBlockState()
                : Blocks.AIR.defaultBlockState();
            level.setBlock(pos, replacement, Block.UPDATE_ALL);
            level.gameEvent(null, GameEvent.BLOCK_DESTROY, pos);
            level.playSound(null, pos, SoundEvents.COBWEB_BREAK, SoundSource.BLOCKS, 0.40F, 1.25F);
            level.sendParticles(
                FRAY_SILK_DUST,
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                8, 0.30, 0.30, 0.30, 0.03
            );
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        int decay = state.getValue(DECAY);
        if (decay == 1 && random.nextInt(5) == 0) {
            double x = pos.getX() + 0.15 + random.nextDouble() * 0.7;
            double y = pos.getY() + 0.15 + random.nextDouble() * 0.7;
            double z = pos.getZ() + 0.15 + random.nextDouble() * 0.7;
            level.addParticle(FRAY_SILK_DUST, x, y, z, 0.0, -0.02, 0.0);
        } else if (decay >= 2 && random.nextInt(2) == 0) {
            double x = pos.getX() + 0.1 + random.nextDouble() * 0.8;
            double y = pos.getY() + 0.1 + random.nextDouble() * 0.8;
            double z = pos.getZ() + 0.1 + random.nextDouble() * 0.8;
            level.addParticle(CRITICAL_SILK_DUST, x, y, z, 0.0, -0.03, 0.0);
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(
        ItemStack stack, BlockState state, Level level, BlockPos pos,
        Player player, InteractionHand hand, BlockHitResult hitResult
    ) {
        if (WebshaftDigManager.isShears(stack)) {
            if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
                WebshaftDigManager.shearsTrimConnected(serverLevel, pos, player, hand, true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    protected BlockState updateShape(
        BlockState state, Direction direction, BlockState neighborState,
        LevelAccessor level, BlockPos pos, BlockPos neighborPos
    ) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (context.isAbove(Shapes.block(), pos, true) && !context.isDescending()) {
            return TOP_STAND_SHAPE;
        }
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return !state.getValue(WATERLOGGED);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return new ItemStack(ModItems.WEBSHAFT_WEAVER.get());
    }
}
