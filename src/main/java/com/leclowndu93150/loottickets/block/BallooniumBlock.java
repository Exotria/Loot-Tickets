package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.entity.RisingBallooniumEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Shiny red balloon-styled block that falls UPWARD instead of downward until hitting a ceiling.
 * Drops itself when mined, resumes rising if the block above is removed, and pops if it reaches
 * the top of the sky.
 */
public class BallooniumBlock extends Block {

    public BallooniumBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        level.scheduleTick(pos, this, 2);
    }

    @Override
    protected BlockState updateShape(
        BlockState state,
        Direction direction,
        BlockState neighborState,
        LevelAccessor level,
        BlockPos pos,
        BlockPos neighborPos
    ) {
        level.scheduleTick(pos, this, 2);
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (pos.getY() >= level.getMaxBuildHeight() - 1) {
            level.removeBlock(pos, false);
            popEffects(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            return;
        }
        if (canRiseInto(level.getBlockState(pos.above()))) {
            level.removeBlock(pos, false);
            RisingBallooniumEntity rising = RisingBallooniumEntity.spawn(level, pos);
            level.addFreshEntity(rising);
        }
    }

    public static boolean canRiseInto(BlockState aboveState) {
        return aboveState.isAir() || aboveState.canBeReplaced();
    }

    public static void popEffects(ServerLevel level, double x, double y, double z) {
        level.playSound(null, x, y, z, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 1.0F, 1.6F);
        level.playSound(null, x, y, z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.BLOCKS, 0.35F, 1.8F);
        level.sendParticles(ParticleTypes.CLOUD, x, y, z, 10, 0.25, 0.25, 0.25, 0.06);
    }
}
