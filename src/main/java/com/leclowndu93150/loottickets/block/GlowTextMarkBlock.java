package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.registry.ModDataComponents;
import com.leclowndu93150.loottickets.registry.ModItems;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Glowing 1x1 wall/floor/ceiling text mark placed by the Glow Marker in Text mode.
 * Rendered via the optimized GlowTextMarkBlockEntityRenderer (1x1 AABB, backface culled,
 * cached line layout, distance-LOD outline).
 */
public class GlowTextMarkBlock extends GlowMarkBlock {

    public static final MapCodec<GlowTextMarkBlock> CODEC = simpleCodec(GlowTextMarkBlock::new);

    public GlowTextMarkBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GlowTextMarkBlockEntity(pos, state);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        ItemStack stack = new ItemStack(ModItems.GLOW_MARKER.get());
        if (level.getBlockEntity(pos) instanceof GlowTextMarkBlockEntity be) {
            stack.set(ModDataComponents.GLOW_MARKER_DATA.get(), be.toMarkerData());
        }
        return stack;
    }
}
