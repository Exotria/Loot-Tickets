package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.item.BaseInABoxItem;
import com.leclowndu93150.loottickets.registry.ModBlockEntities;
import com.leclowndu93150.loottickets.registry.ModBlocks;
import com.leclowndu93150.loottickets.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.stream.IntStream;

/**
 * Anchor BlockEntity at floor center (0, 0, 1) of a deployed Base in a Box v2 3x3x3 unfolding tent.
 * Holds the tent's 27-slot compact camp chest storage and orientation so breaking any tent block
 * folds the entire tent neatly back into a single Base in a Box item without losing contents.
 */
public class TentCoreBlockEntity extends RandomizableContainerBlockEntity implements WorldlyContainer {

    public static final int SLOT_COUNT = 27;
    private static final int[] ALL_SLOTS = IntStream.range(0, SLOT_COUNT).toArray();

    private NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private Direction tentForward = Direction.NORTH;
    private boolean folding = false;

    public TentCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TENT_CORE.get(), pos, state);
    }

    public Direction getTentForward() {
        return tentForward;
    }

    public void setTentForward(Direction forward) {
        this.tentForward = (forward != null && forward.getAxis().isHorizontal()) ? forward : Direction.NORTH;
        setChanged();
    }

    public boolean isFolding() {
        return folding;
    }

    /**
     * Folds up the entire 3x3x3 tent, drops any stored chest items safely, clears all tent blocks,
     * and drops 1 Base in a Box item back for reuse.
     */
    public void foldTent(Level level) {
        if (this.folding || level.isClientSide) {
            return;
        }
        this.folding = true;
        BlockPos corePos = this.getBlockPos();
        Direction forward = this.tentForward;

        // Core sits at local (0, 0, 1), so origin (0, 0, 0) is one step opposite forward
        BlockPos origin = corePos.relative(forward.getOpposite());

        // Drop chest contents cleanly before clearing blocks
        Containers.dropContents(level, corePos, this);

        for (int ry = 0; ry < BaseInABoxItem.HEIGHT; ry++) {
            for (int rz = 0; rz < BaseInABoxItem.DEPTH; rz++) {
                for (int rx = -BaseInABoxItem.HALF_WIDTH; rx <= BaseInABoxItem.HALF_WIDTH; rx++) {
                    BlockPos p = BaseInABoxItem.localToWorld(origin, forward, rx, ry, rz);
                    BlockState s = level.getBlockState(p);
                    if (s.is(ModBlocks.TENT_CORE.get()) || s.is(ModBlocks.TENT_PART.get())) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
        }

        Containers.dropItemStack(level, corePos.getX() + 0.5, corePos.getY() + 0.5, corePos.getZ() + 0.5,
            new ItemStack(ModItems.BASE_IN_A_BOX.get()));
        level.playSound(null, corePos, SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 1.0F, 1.15F);
        level.playSound(null, corePos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.7F, 1.25F);
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.CLOUD,
                corePos.getX() + 0.5, corePos.getY() + 0.9, corePos.getZ() + 0.5,
                22, 1.1, 0.8, 1.1, 0.05);
        }
    }

    @Nullable
    public static TentCoreBlockEntity findNearestCore(Level level, BlockPos from) {
        if (level.getBlockEntity(from) instanceof TentCoreBlockEntity direct) {
            return direct;
        }
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (level.getBlockEntity(from.offset(dx, dy, dz)) instanceof TentCoreBlockEntity core) {
                        return core;
                    }
                }
            }
        }
        return null;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return ALL_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int index, ItemStack itemStack, @Nullable Direction direction) {
        return true;
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        return true;
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.loottickets.tent_chest");
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return this.items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    public int getContainerSize() {
        return SLOT_COUNT;
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return ChestMenu.threeRows(containerId, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, this.items, registries);
        tag.putString("TentForward", this.tentForward.getName());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, this.items, registries);
        if (tag.contains("TentForward")) {
            Direction d = Direction.byName(tag.getString("TentForward"));
            if (d != null && d.getAxis().isHorizontal()) {
                this.tentForward = d;
            }
        }
    }
}
