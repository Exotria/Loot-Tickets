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
 * Chunk-baked glowing symbol mark (NO BlockEntityRenderer!).
 * Renders directly inside the static chunk mesh via GlowSymbolBakedModel + ModelData + BlockColor,
 * giving vanilla-torch GPU performance even when spammed across megacaverns.
 */
public class GlowSymbolMarkBlock extends GlowMarkBlock {

    public static final MapCodec<GlowSymbolMarkBlock> CODEC = simpleCodec(GlowSymbolMarkBlock::new);

    public GlowSymbolMarkBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GlowSymbolMarkBlockEntity(pos, state);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        ItemStack stack = new ItemStack(ModItems.GLOW_MARKER.get());
        if (level.getBlockEntity(pos) instanceof GlowSymbolMarkBlockEntity be) {
            stack.set(ModDataComponents.GLOW_MARKER_DATA.get(), be.toMarkerData());
        }
        return stack;
    }
}
