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
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Modular part of a deployed Base in a Box v2 3x3x3 A-frame tent with outer-edge canvas walls,
 * openable cloth tent door, integrated vanilla-textured 2-block Red Bed, Crafting Table, working
 * Furnace, far-corner Lantern, and pitched tent roof. Breaking any block packs the entire tent back
 * into 1 Base in a Box v2 item and safely drops furnace contents.
 */
public class TentPartBlock extends Block {

    public enum PartRole implements StringRepresentable {
        CORNER_FL("corner_fl"),
        CORNER_FR("corner_fr"),
        CORNER_BL("corner_bl"),
        CORNER_BR_LANTERN("corner_br_lantern"),
        WALL_LEFT("wall_left"),
        WALL_RIGHT("wall_right"),
        WALL_BACK("wall_back"),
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

    private static final VoxelShape SHAPE_BED = Block.box(0.0, 0.0, 0.0, 16.0, 9.0, 16.0);
    private static final VoxelShape SHAPE_FULL = Shapes.block();
    private static final VoxelShape SHAPE_ROOF = Block.box(0.0, 0.0, 0.0, 16.0, 12.0, 16.0);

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
        PartRole role = state.getValue(ROLE);
        if (role == PartRole.BED_FOOT || role == PartRole.BED_HEAD) {
            return SHAPE_BED;
        }
        if (role.isRoof()) {
            return SHAPE_ROOF;
        }
        return SHAPE_FULL;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(ROLE).isOpenDoor()) {
            return Shapes.empty();
        }
        return super.getCollisionShape(state, level, pos, context);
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
                serverPlayer.setRespawnPosition(level.dimension(), pos.above(), player.getYRot(), false, true);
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
