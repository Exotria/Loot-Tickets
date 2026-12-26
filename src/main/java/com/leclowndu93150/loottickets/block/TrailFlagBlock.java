package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.component.SunglassesUpgrades;
import com.leclowndu93150.loottickets.item.ChilledSunglassesItem;
import com.leclowndu93150.loottickets.network.TrailSplinePayload;
import com.leclowndu93150.loottickets.registry.ModBlocks;
import com.leclowndu93150.loottickets.registry.ModItems;
import com.leclowndu93150.loottickets.trail.TrailFlagSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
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
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Light-emitting, zero-BlockEntity, zero-ticking directional Trail Flag.
 * Points visually along one of 8 baked compass directions (or upright if chain origin) toward
 * the previously placed flag. Right-clicking while wearing Trail Sight Sunglasses queries the
 * server's permanent SavedData chain on demand and renders a ghostly spline path.
 */
public class TrailFlagBlock extends Block implements SimpleWaterloggedBlock {

    public enum VerticalTilt implements net.minecraft.util.StringRepresentable {
        LEVEL("level"),
        UP_DIAG("up_diag"),
        DOWN_DIAG("down_diag"),
        STRAIGHT_UP("straight_up"),
        STRAIGHT_DOWN("straight_down");

        private final String name;

        VerticalTilt(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }
    }

    /** 0 = origin upright, 1 = N, 2 = NE, 3 = E, 4 = SE, 5 = S, 6 = SW, 7 = W, 8 = NW. */
    public static final IntegerProperty DIR = IntegerProperty.create("dir", 0, 8);
    /** Outward surface normal: UP = floor, DOWN = ceiling, N/E/S/W = wall-mounted. */
    public static final net.minecraft.world.level.block.state.properties.DirectionProperty ATTACHMENT = BlockStateProperties.FACING;
    public static final net.minecraft.world.level.block.state.properties.EnumProperty<VerticalTilt> TILT =
        net.minecraft.world.level.block.state.properties.EnumProperty.create("tilt", VerticalTilt.class);
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    private static final VoxelShape SHAPE_FLOOR = Block.box(6.0, 0.0, 6.0, 10.0, 15.0, 10.0);
    private static final VoxelShape SHAPE_CEILING = Block.box(6.0, 1.0, 6.0, 10.0, 16.0, 10.0);
    private static final VoxelShape SHAPE_WALL_NORTH = Block.box(5.0, 4.0, 9.0, 11.0, 15.0, 16.0);
    private static final VoxelShape SHAPE_WALL_SOUTH = Block.box(5.0, 4.0, 0.0, 11.0, 15.0, 7.0);
    private static final VoxelShape SHAPE_WALL_EAST = Block.box(0.0, 4.0, 5.0, 7.0, 15.0, 11.0);
    private static final VoxelShape SHAPE_WALL_WEST = Block.box(9.0, 4.0, 5.0, 16.0, 15.0, 11.0);

    public TrailFlagBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(DIR, 0)
            .setValue(ATTACHMENT, Direction.UP)
            .setValue(TILT, VerticalTilt.LEVEL)
            .setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(DIR, ATTACHMENT, TILT, WATERLOGGED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(ATTACHMENT)) {
            case DOWN -> SHAPE_CEILING;
            case NORTH -> SHAPE_WALL_NORTH;
            case SOUTH -> SHAPE_WALL_SOUTH;
            case EAST -> SHAPE_WALL_EAST;
            case WEST -> SHAPE_WALL_WEST;
            default -> SHAPE_FLOOR;
        };
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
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

    public static boolean canPlaceAt(Level level, BlockPos pos, Player player, ItemStack stack) {
        if (!level.isInWorldBounds(pos)) return false;
        if (player != null && !player.mayUseItemAt(pos, Direction.UP, stack)) return false;
        BlockState existing = level.getBlockState(pos);
        if (!existing.isAir() && !existing.canBeReplaced()) return false;
        FluidState fluid = level.getFluidState(pos);
        return fluid.isEmpty() || fluid.getType() == Fluids.WATER;
    }

    public static void placeFromWand(ServerLevel level, BlockPos pos, ServerPlayer player) {
        placeFromWand(level, pos, Direction.UP, player);
    }

    public static void placeFromWand(ServerLevel level, BlockPos pos, Direction clickedFace, ServerPlayer player) {
        BlockPos prevPos = TrailFlagSavedData.get(level).recordPlacement(player.getUUID(), pos);
        int dirIndex = prevPos != null ? computeCompassDir(pos, prevPos) : 0;
        VerticalTilt tilt = prevPos != null ? computeVerticalTilt(pos, prevPos) : VerticalTilt.LEVEL;
        boolean waterlogged = level.getFluidState(pos).getType() == Fluids.WATER;
        Direction attachment = clickedFace != null ? clickedFace : Direction.UP;

        BlockState state = ModBlocks.TRAIL_FLAG.get().defaultBlockState()
            .setValue(DIR, dirIndex)
            .setValue(ATTACHMENT, attachment)
            .setValue(TILT, tilt)
            .setValue(WATERLOGGED, waterlogged);
        level.setBlock(pos, state, Block.UPDATE_ALL);
        level.gameEvent(player, GameEvent.BLOCK_PLACE, pos);

        level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.75F, 1.25F);
        level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.5F, 1.35F);
        level.sendParticles(ParticleTypes.GLOW, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5, 6, 0.15, 0.2, 0.15, 0.02);
    }

    /**
     * Maps horizontal delta from {@code from} to {@code target} into 1..8 (N, NE, E, SE, S, SW, W, NW).
     */
    public static int computeCompassDir(BlockPos from, BlockPos target) {
        int dx = target.getX() - from.getX();
        int dz = target.getZ() - from.getZ();
        if (dx == 0 && dz == 0) {
            return 0;
        }
        // Angle clockwise from North (-Z): N=0, E=90, S=180, W=270
        double deg = Math.toDegrees(Math.atan2(dx, -dz));
        if (deg < 0.0) {
            deg += 360.0;
        }
        int octant = (int) Math.floor((deg + 22.5) / 45.0) % 8;
        return octant + 1;
    }

    /**
     * Determines whether the arrow should tilt diagonally or straight up/down when elevation changes.
     */
    public static VerticalTilt computeVerticalTilt(BlockPos from, BlockPos target) {
        int dx = target.getX() - from.getX();
        int dy = target.getY() - from.getY();
        int dz = target.getZ() - from.getZ();
        if (Math.abs(dy) < 2) {
            return VerticalTilt.LEVEL;
        }
        double horiz = Math.hypot(dx, dz);
        double elevDeg = Math.toDegrees(Math.atan2(dy, horiz));
        if (elevDeg >= 55.0) {
            return VerticalTilt.STRAIGHT_UP;
        }
        if (elevDeg <= -55.0) {
            return VerticalTilt.STRAIGHT_DOWN;
        }
        if (elevDeg >= 20.0) {
            return VerticalTilt.UP_DIAG;
        }
        if (elevDeg <= -20.0) {
            return VerticalTilt.DOWN_DIAG;
        }
        return VerticalTilt.LEVEL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }

        ItemStack wornGlasses = ChilledSunglassesItem.getEquippedSunglasses(serverPlayer);
        SunglassesUpgrades upgrades = wornGlasses.isEmpty()
            ? SunglassesUpgrades.EMPTY
            : ChilledSunglassesItem.getUpgrades(wornGlasses);

        if (!upgrades.isTrailVisionActive()) {
            serverPlayer.displayClientMessage(
                Component.translatable("message.loottickets.trail_flag.need_glasses")
                    .withStyle(ChatFormatting.YELLOW),
                true
            );
            return InteractionResult.CONSUME;
        }

        boolean forward = upgrades.trailFollowForward();
        List<BlockPos> waypoints = TrailFlagSavedData.get(serverLevel)
            .queryWaypoints(pos, forward, Math.max(4, Config.trailFlagWaypoints));

        if (waypoints.size() < 2) {
            serverPlayer.displayClientMessage(
                Component.translatable(
                    forward ? "message.loottickets.trail_flag.end_forward" : "message.loottickets.trail_flag.end_back"
                ).withStyle(ChatFormatting.GRAY),
                true
            );
            serverLevel.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.5F, 0.75F);
            return InteractionResult.CONSUME;
        }

        PacketDistributor.sendToPlayer(
            serverPlayer,
            new TrailSplinePayload(serverLevel.dimension().location(), waypoints, forward)
        );
        serverLevel.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.75F, forward ? 1.35F : 1.05F);
        serverPlayer.displayClientMessage(
            Component.translatable(
                forward ? "message.loottickets.trail_flag.showing_forward" : "message.loottickets.trail_flag.showing_back",
                waypoints.size()
            ).withStyle(forward ? ChatFormatting.GOLD : ChatFormatting.AQUA),
            true
        );
        return InteractionResult.CONSUME;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return new ItemStack(ModItems.TICKET_EXTRACTOR.get());
    }
}
