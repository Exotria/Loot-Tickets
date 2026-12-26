package com.leclowndu93150.loottickets.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
import org.joml.Vector3f;

/**
 * Placeable Dimensional Completionist Trophy earned at 100% dimension discovery in the Loot Catalog.
 * Emits soft light and themed ambient sparkles, and chimes when admired.
 */
public class DimensionalTrophyBlock extends HorizontalDirectionalBlock {

    public enum Theme {
        OVERWORLD("overworld", new Vector3f(0.18F, 0.86F, 0.45F), ChatFormatting.GREEN, "message.loottickets.trophy.overworld"),
        NETHER("nether", new Vector3f(0.98F, 0.42F, 0.14F), ChatFormatting.GOLD, "message.loottickets.trophy.nether"),
        END("end", new Vector3f(0.76F, 0.34F, 0.96F), ChatFormatting.LIGHT_PURPLE, "message.loottickets.trophy.end"),
        MODDED("modded", new Vector3f(0.28F, 0.88F, 0.96F), ChatFormatting.AQUA, "message.loottickets.trophy.modded");

        public static final Codec<Theme> CODEC = Codec.STRING.xmap(Theme::byName, t -> t.name);

        public final String name;
        public final DustParticleOptions sparkle;
        public final ChatFormatting color;
        public final String saluteKey;

        Theme(String name, Vector3f rgb, ChatFormatting color, String saluteKey) {
            this.name = name;
            this.sparkle = new DustParticleOptions(rgb, 0.75F);
            this.color = color;
            this.saluteKey = saluteKey;
        }

        public static Theme byName(String raw) {
            for (Theme t : values()) {
                if (t.name.equals(raw)) return t;
            }
            return OVERWORLD;
        }
    }

    public static final MapCodec<DimensionalTrophyBlock> CODEC = RecordCodecBuilder.mapCodec(instance ->
        instance.group(
            Theme.CODEC.fieldOf("theme").forGetter(b -> b.theme),
            propertiesCodec()
        ).apply(instance, DimensionalTrophyBlock::new)
    );

    private static final VoxelShape SHAPE = Shapes.or(
        Block.box(2.0, 0.0, 2.0, 14.0, 3.0, 14.0),
        Block.box(4.0, 3.0, 4.0, 12.0, 5.0, 12.0),
        Block.box(6.0, 5.0, 6.0, 10.0, 9.0, 10.0),
        Block.box(3.5, 9.0, 3.5, 12.5, 15.0, 12.5)
    );

    private final Theme theme;

    public DimensionalTrophyBlock(Theme theme, BlockBehaviour.Properties properties) {
        super(properties);
        this.theme = theme;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public Theme getTheme() {
        return theme;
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
        return SHAPE;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType pathComputationType) {
        return false;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide) {
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.85F, 1.15F + level.random.nextFloat() * 0.2F);
            player.displayClientMessage(
                Component.translatable(theme.saluteKey).withStyle(theme.color),
                true
            );
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(5) == 0) {
            double x = pos.getX() + 0.25 + random.nextDouble() * 0.5;
            double y = pos.getY() + 0.65 + random.nextDouble() * 0.45;
            double z = pos.getZ() + 0.25 + random.nextDouble() * 0.5;
            level.addParticle(theme.sparkle, x, y, z, 0.0, 0.02, 0.0);
        }
        if (random.nextInt(14) == 0) {
            double x = pos.getX() + 0.3 + random.nextDouble() * 0.4;
            double y = pos.getY() + 0.95;
            double z = pos.getZ() + 0.3 + random.nextDouble() * 0.4;
            level.addParticle(ParticleTypes.END_ROD, x, y, z, 0.0, 0.015, 0.0);
        }
    }
}
