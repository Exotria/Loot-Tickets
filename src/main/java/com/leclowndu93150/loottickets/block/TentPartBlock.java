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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Modular part of a deployed Base in a Box v2 3x3x3 A-frame tent with outer-edge canvas walls,
 * continuous groundsheet tarp, openable cloth tent door, floor sleeping bag, integrated
 * vanilla-textured Crafting Table, working Furnace, far-corner Lantern, and pitched tent roof.
 * Breaking any block packs the entire tent back into 1 Base in a Box v2 item and safely drops
 * furnace contents.
 */
public class TentPartBlock extends Block {

    public enum PartRole implements StringRepresentable {
        CORNER_FL("corner_fl"),
        CORNER_FL_LOWER("corner_fl_lower"),
        CORNER_FR("corner_fr"),
        CORNER_FR_LOWER("corner_fr_lower"),
        CORNER_BL("corner_bl"),
        CORNER_BR_LANTERN("corner_br_lantern"),
        WALL_LEFT("wall_left"),
        WALL_RIGHT("wall_right"),
        WALL_BACK("wall_back"),
        WALL_BACK_LOWER("wall_back_lower"),
        DOOR_LOWER_CLOSED("door_lower_closed"),
        DOOR_LOWER_OPEN("door_lower_open"),
        DOOR_UPPER_CLOSED("door_upper_closed"),
        DOOR_UPPER_OPEN("door_upper_open"),
        BED_FOOT("bed_foot"),
        BED_HEAD("bed_head"),
        CRAFTING("crafting"),
        FURNACE("furnace"),
        FURNACE_LIT("furnace_lit"),
        ROOF_LEFT_FRONT("roof_left_front"),
        ROOF_LEFT_MID("roof_left_mid"),
        ROOF_LEFT_BACK("roof_left_back"),
        ROOF_RIGHT_FRONT("roof_right_front"),
        ROOF_RIGHT_MID("roof_right_mid"),
        ROOF_RIGHT_BACK("roof_right_back"),
        ROOF_RIDGE_FRONT("roof_ridge_front"),
        ROOF_RIDGE_MID("roof_ridge_mid"),
        ROOF_RIDGE_BACK("roof_ridge_back");

        private final String name;

        PartRole(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }

        public boolean isDoor() {
            return this == DOOR_LOWER_CLOSED || this == DOOR_LOWER_OPEN
                || this == DOOR_UPPER_CLOSED || this == DOOR_UPPER_OPEN;
        }

        public boolean isOpenDoor() {
            return this == DOOR_LOWER_OPEN || this == DOOR_UPPER_OPEN;
        }

        public boolean isRoof() {
            return this.name.startsWith("roof_");
        }
    }

    public static final EnumProperty<PartRole> ROLE = EnumProperty.create("role", PartRole.class);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    private static final Map<PartRole, Map<Direction, VoxelShape>> OUTLINE_SHAPES = new EnumMap<>(PartRole.class);
    private static final Map<PartRole, Map<Direction, VoxelShape>> COLLISION_SHAPES = new EnumMap<>(PartRole.class);

    static {
        for (PartRole role : PartRole.values()) {
            List<AABB> outlineBoxes = canonicalOutlineBoxes(role);
            List<AABB> collisionBoxes = canonicalCollisionBoxes(role, outlineBoxes);
            Map<Direction, VoxelShape> oMap = new EnumMap<>(Direction.class);
            Map<Direction, VoxelShape> cMap = new EnumMap<>(Direction.class);
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                oMap.put(dir, buildRotatedShape(outlineBoxes, dir));
                cMap.put(dir, buildRotatedShape(collisionBoxes, dir));
            }
            OUTLINE_SHAPES.put(role, oMap);
            COLLISION_SHAPES.put(role, cMap);
        }
    }

    private static AABB px(double x0, double y0, double z0, double x1, double y1, double z1) {
        return new AABB(x0 / 16.0, y0 / 16.0, z0 / 16.0, x1 / 16.0, y1 / 16.0, z1 / 16.0);
    }

    private static List<AABB> canonicalOutlineBoxes(PartRole role) {
        AABB wallLeft = px(0, 0, 0, 2, 16, 16);
        AABB wallRight = px(14, 0, 0, 16, 16, 16);
        AABB wallBack = px(0, 0, 0, 16, 16, 2);
        return switch (role) {
            case WALL_LEFT -> List.of(wallLeft);
            case WALL_RIGHT -> List.of(wallRight);
            case WALL_BACK -> List.of(wallBack);
            case WALL_BACK_LOWER -> List.of(wallBack, px(0, 0, 2, 16, 1, 16));
            case CORNER_FL -> List.of(wallLeft, px(2, 0, 14, 16, 16, 16));
            case CORNER_FL_LOWER -> List.of(wallLeft, px(2, 0, 14, 16, 16, 16), px(2, 0, 0, 16, 1, 14));
            case CORNER_FR -> List.of(wallRight, px(0, 0, 14, 14, 16, 16));
            case CORNER_FR_LOWER -> List.of(wallRight, px(0, 0, 14, 14, 16, 16), px(0, 0, 0, 14, 1, 14));
            case CORNER_BL -> List.of(wallLeft, px(2, 0, 0, 16, 16, 2));
            case CORNER_BR_LANTERN -> List.of(wallRight, px(0, 0, 0, 14, 16, 2), px(8.5, 3, 2.5, 13.5, 14.5, 7.5));
            case DOOR_LOWER_CLOSED -> List.of(px(0, 0, 0, 16, 1, 16), px(0, 1, 14, 16, 16, 16));
            case DOOR_UPPER_CLOSED -> List.of(px(0, 0, 14, 16, 16, 16));
            case DOOR_LOWER_OPEN -> List.of(px(0, 0, 0, 16, 1, 16), px(0, 1, 14, 2.5, 16, 16), px(13.5, 1, 14, 16, 16, 16));
            case DOOR_UPPER_OPEN -> List.of(px(0, 14, 14, 16, 16, 16), px(0, 0, 14, 2.5, 14, 16), px(13.5, 0, 14, 16, 14, 16));
            case BED_FOOT -> List.of(wallLeft, px(2, 0, 0, 16, 1, 16), px(3, 1, 0, 14, 3.5, 14));
            case BED_HEAD -> List.of(wallLeft, px(2, 0, 0, 16, 16, 2), px(2, 0, 2, 16, 1, 16), px(3, 1, 2.5, 14, 4.2, 16));
            case CRAFTING, FURNACE, FURNACE_LIT -> List.of(px(0, 0, 0, 16, 16, 16));
            case ROOF_LEFT_FRONT -> List.of(px(0, 1, 0, 8, 5, 16), px(8, 4, 0, 16, 9, 16), px(0, 0, 14, 16, 7, 16));
            case ROOF_LEFT_MID -> List.of(px(0, 1, 0, 8, 5, 16), px(8, 4, 0, 16, 9, 16));
            case ROOF_LEFT_BACK -> List.of(px(0, 1, 0, 8, 5, 16), px(8, 4, 0, 16, 9, 16), px(0, 0, 0, 16, 7, 2));
            case ROOF_RIGHT_FRONT -> List.of(px(8, 1, 0, 16, 5, 16), px(0, 4, 0, 8, 9, 16), px(0, 0, 14, 16, 7, 16));
            case ROOF_RIGHT_MID -> List.of(px(8, 1, 0, 16, 5, 16), px(0, 4, 0, 8, 9, 16));
            case ROOF_RIGHT_BACK -> List.of(px(8, 1, 0, 16, 5, 16), px(0, 4, 0, 8, 9, 16), px(0, 0, 0, 16, 7, 2));
            case ROOF_RIDGE_FRONT -> List.of(px(0, 7, 0, 16, 14, 16), px(0, 0, 14, 16, 10, 16));
            case ROOF_RIDGE_MID -> List.of(px(0, 7, 0, 16, 14, 16));
            case ROOF_RIDGE_BACK -> List.of(px(0, 7, 0, 16, 14, 16), px(0, 0, 0, 16, 10, 2));
        };
    }

    private static List<AABB> canonicalCollisionBoxes(PartRole role, List<AABB> outlineBoxes) {
        return switch (role) {
            case DOOR_LOWER_OPEN -> List.of(px(0, 0, 0, 16, 1, 16));
            case DOOR_UPPER_OPEN -> List.of();
            default -> outlineBoxes;
        };
    }

    private static VoxelShape buildRotatedShape(List<AABB> boxes, Direction facing) {
        if (boxes.isEmpty()) {
            return Shapes.empty();
        }
        VoxelShape shape = Shapes.empty();
        for (AABB b : boxes) {
            AABB rot = switch (facing) {
                case EAST -> new AABB(1.0 - b.maxZ, b.minY, b.minX, 1.0 - b.minZ, b.maxY, b.maxX);
                case SOUTH -> new AABB(1.0 - b.maxX, b.minY, 1.0 - b.maxZ, 1.0 - b.minX, b.maxY, 1.0 - b.minZ);
                case WEST -> new AABB(b.minZ, b.minY, 1.0 - b.maxX, b.maxZ, b.maxY, 1.0 - b.minX);
                default -> b;
            };
            shape = Shapes.or(shape, Shapes.box(rot.minX, rot.minY, rot.minZ, rot.maxX, rot.maxY, rot.maxZ));
        }
        return shape;
    }

    public TentPartBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(ROLE, PartRole.WALL_BACK)
            .setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ROLE, FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINE_SHAPES.get(state.getValue(ROLE)).getOrDefault(state.getValue(FACING), Shapes.block());
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return COLLISION_SHAPES.get(state.getValue(ROLE)).getOrDefault(state.getValue(FACING), Shapes.block());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        PartRole role = state.getValue(ROLE);

        // Shift-right-click any wall/roof/door panel to pack the tent up neatly
        if (player.isShiftKeyDown() && !role.isOpenDoor()) {
            if (!level.isClientSide) {
                TentCoreBlockEntity core = TentCoreBlockEntity.findNearestCore(level, pos);
                if (core != null) {
                    core.foldTent(level);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (role.isDoor()) {
            if (!level.isClientSide) {
                toggleDoor(level, pos, state, role);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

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

        if (role == PartRole.FURNACE || role == PartRole.FURNACE_LIT) {
            if (!level.isClientSide) {
                TentCoreBlockEntity core = TentCoreBlockEntity.findNearestCore(level, pos);
                if (core != null) {
                    player.openMenu(core);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (role == PartRole.BED_FOOT || role == PartRole.BED_HEAD) {
            if (!level.isClientSide && player instanceof ServerPlayer serverPlayer && level instanceof ServerLevel serverLevel) {
                TentCoreBlockEntity core = TentCoreBlockEntity.findNearestCore(level, pos);
                BlockPos respawnPos = core != null ? core.getBlockPos() : pos.above();
                serverPlayer.setRespawnPosition(level.dimension(), respawnPos, player.getYRot(), false, true);
                if (serverLevel.dimension() == Level.OVERWORLD && (serverLevel.isNight() || serverLevel.isThundering())) {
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

        return InteractionResult.PASS;
    }

    private static void toggleDoor(Level level, BlockPos pos, BlockState state, PartRole role) {
        boolean opening = (role == PartRole.DOOR_LOWER_CLOSED || role == PartRole.DOOR_UPPER_CLOSED);
        boolean isLower = (role == PartRole.DOOR_LOWER_CLOSED || role == PartRole.DOOR_LOWER_OPEN);
        PartRole newSelf = isLower
            ? (opening ? PartRole.DOOR_LOWER_OPEN : PartRole.DOOR_LOWER_CLOSED)
            : (opening ? PartRole.DOOR_UPPER_OPEN : PartRole.DOOR_UPPER_CLOSED);
        BlockPos otherPos = isLower ? pos.above() : pos.below();
        PartRole newOther = isLower
            ? (opening ? PartRole.DOOR_UPPER_OPEN : PartRole.DOOR_UPPER_CLOSED)
            : (opening ? PartRole.DOOR_LOWER_OPEN : PartRole.DOOR_LOWER_CLOSED);

        level.setBlock(pos, state.setValue(ROLE, newSelf), 3);
        BlockState otherState = level.getBlockState(otherPos);
        if (otherState.is(ModBlocks.TENT_PART.get()) && otherState.getValue(ROLE).isDoor()) {
            level.setBlock(otherPos, otherState.setValue(ROLE, newOther), 3);
        }
        level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.8F, opening ? 1.2F : 0.85F);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        // Ignore door open/close or furnace lit state swaps — only fold when actually broken/replaced by another block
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
        return new ItemStack(ModItems.BASE_IN_A_BOX_V2.get());
    }
}
