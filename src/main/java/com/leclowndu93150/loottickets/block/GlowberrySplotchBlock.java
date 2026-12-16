package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.registry.ModItems;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.MultifaceSpreader;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.entity.player.Player;

import java.util.Set;
import java.util.function.ToIntFunction;

public class GlowberrySplotchBlock extends MultifaceBlock implements SimpleWaterloggedBlock {

    public static final MapCodec<GlowberrySplotchBlock> CODEC = simpleCodec(GlowberrySplotchBlock::new);
    private static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private final MultifaceSpreader spreader = new MultifaceSpreader(this);

    public GlowberrySplotchBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(WATERLOGGED, false));
    }

    public static ToIntFunction<BlockState> emission(int light) {
        return state -> MultifaceBlock.hasAnyFace(state) ? light : 0;
    }

    @Override
    protected MapCodec<? extends MultifaceBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(WATERLOGGED);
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
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext useContext) {
        if (useContext.getItemInHand().is(ModItems.ENDLESS_GLOWBERRY_TORCH.get())) {
            return super.canBeReplaced(state, useContext);
        }
        return true;
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getFluidState().isEmpty();
    }

    @Override
    public MultifaceSpreader getSpreader() {
        return this.spreader;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return new ItemStack(ModItems.ENDLESS_GLOWBERRY_TORCH.get());
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(14) != 0) {
            return;
        }
        Set<Direction> faces = MultifaceBlock.availableFaces(state);
        if (faces.isEmpty()) {
            return;
        }
        Direction[] faceArray = faces.toArray(new Direction[0]);
        Direction face = faceArray[random.nextInt(faceArray.length)];

        double x = pos.getX() + 0.5 + face.getStepX() * 0.42 + (face.getStepX() == 0 ? (random.nextDouble() - 0.5) * 0.5 : 0.0);
        double y = pos.getY() + 0.5 + face.getStepY() * 0.42 + (face.getStepY() == 0 ? (random.nextDouble() - 0.5) * 0.5 : 0.0);
        double z = pos.getZ() + 0.5 + face.getStepZ() * 0.42 + (face.getStepZ() == 0 ? (random.nextDouble() - 0.5) * 0.5 : 0.0);

        level.addParticle(ParticleTypes.GLOW, x, y, z, 0.0, 0.0, 0.0);
    }
}
