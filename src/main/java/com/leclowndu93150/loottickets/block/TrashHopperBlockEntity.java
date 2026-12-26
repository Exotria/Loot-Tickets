package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.registry.ModBlockEntities;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import com.leclowndu93150.loottickets.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.List;
import java.util.Objects;

/**
 * Filtered Trash Hopper block entity.
 * Transfers and voids items a full stack at a time while preserving an 18-slot ghost filter.
 */
public class TrashHopperBlockEntity extends BaseContainerBlockEntity {

    public static final int BUFFER_SIZE = 5;
    public static final int FILTER_SIZE = 18;
    private static final int TRANSFER_COOLDOWN_TICKS = 8;

    private NonNullList<ItemStack> items = NonNullList.withSize(BUFFER_SIZE, ItemStack.EMPTY);
    private final NonNullList<ItemStack> filterItems = NonNullList.withSize(FILTER_SIZE, ItemStack.EMPTY);
    private int transferCooldown = 0;

    private final Container filterContainer = new Container() {
        @Override
        public int getContainerSize() {
            return FILTER_SIZE;
        }

        @Override
        public boolean isEmpty() {
            for (ItemStack stack : filterItems) {
                if (!stack.isEmpty()) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public ItemStack getItem(int slot) {
            return (slot >= 0 && slot < FILTER_SIZE) ? filterItems.get(slot) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            if (slot >= 0 && slot < FILTER_SIZE && !filterItems.get(slot).isEmpty()) {
                filterItems.set(slot, ItemStack.EMPTY);
                setChanged();
            }
            return ItemStack.EMPTY;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            if (slot >= 0 && slot < FILTER_SIZE) {
                filterItems.set(slot, ItemStack.EMPTY);
            }
            return ItemStack.EMPTY;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            if (slot >= 0 && slot < FILTER_SIZE) {
                filterItems.set(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
                setChanged();
            }
        }

        @Override
        public void setChanged() {
            TrashHopperBlockEntity.this.setChanged();
        }

        @Override
        public boolean stillValid(Player player) {
            return TrashHopperBlockEntity.this.stillValid(player);
        }

        @Override
        public void clearContent() {
            clearFilter();
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    };

    public TrashHopperBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TRASH_HOPPER.get(), pos, state);
    }

    public Container getFilterContainer() {
        return this.filterContainer;
    }

    public void clearFilter() {
        boolean changed = false;
        for (int i = 0; i < FILTER_SIZE; i++) {
            if (!filterItems.get(i).isEmpty()) {
                filterItems.set(i, ItemStack.EMPTY);
                changed = true;
            }
        }
        if (changed) {
            setChanged();
        }
    }

    public boolean matchesTrashFilter(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        for (ItemStack filter : filterItems) {
            if (filter.isEmpty()) {
                continue;
            }
            if (filter.is(ModItems.LOOT_TICKET.get()) || filter.is(ModItems.MOB_TICKET.get())) {
                if (filter.getItem() == stack.getItem()) {
                    if (!filter.has(ModDataComponents.LOOT_TICKET_DATA.get())) {
                        return true;
                    }
                    if (Objects.equals(
                        filter.get(ModDataComponents.LOOT_TICKET_DATA.get()),
                        stack.get(ModDataComponents.LOOT_TICKET_DATA.get())
                    )) {
                        return true;
                    }
                }
            } else if (filter.is(ModItems.SPAWNER_TICKET.get())) {
                if (stack.is(ModItems.SPAWNER_TICKET.get())) {
                    if (!filter.has(ModDataComponents.SPAWNER_TICKET_DATA.get())) {
                        return true;
                    }
                    if (Objects.equals(
                        filter.get(ModDataComponents.SPAWNER_TICKET_DATA.get()),
                        stack.get(ModDataComponents.SPAWNER_TICKET_DATA.get())
                    )) {
                        return true;
                    }
                }
            } else if (stack.is(filter.getItem())) {
                return true;
            }
        }
        return false;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, TrashHopperBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        be.tick(serverLevel, pos, state);
    }

    private void tick(ServerLevel level, BlockPos pos, BlockState state) {
        // Always sweep any matching trash out of the buffer immediately
        boolean swept = false;
        for (int i = 0; i < BUFFER_SIZE; i++) {
            ItemStack stack = items.get(i);
            if (!stack.isEmpty() && matchesTrashFilter(stack)) {
                items.set(i, ItemStack.EMPTY);
                swept = true;
            }
        }
        if (swept) {
            setChanged();
        }

        if (!state.getValue(TrashHopperBlock.ENABLED)) {
            return;
        }

        if (this.transferCooldown > 0) {
            this.transferCooldown--;
            return;
        }

        boolean moved = tryPushFullStack(level, pos, state.getValue(TrashHopperBlock.FACING));
        if (tryPullFullStack(level, pos)) {
            moved = true;
        }

        if (moved) {
            this.transferCooldown = TRANSFER_COOLDOWN_TICKS;
            setChanged();
        }
    }

    private boolean tryPushFullStack(ServerLevel level, BlockPos pos, Direction facing) {
        BlockPos targetPos = pos.relative(facing);
        IItemHandler target = level.getCapability(Capabilities.ItemHandler.BLOCK, targetPos, facing.getOpposite());
        if (target == null) {
            return false;
        }

        for (int i = 0; i < BUFFER_SIZE; i++) {
            ItemStack stack = items.get(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (matchesTrashFilter(stack)) {
                items.set(i, ItemStack.EMPTY);
                return true;
            }
            ItemStack remainder = ItemHandlerHelper.insertItemStacked(target, stack.copy(), false);
            if (remainder.getCount() < stack.getCount()) {
                items.set(i, remainder);
                return true;
            }
        }
        return false;
    }

    private boolean tryPullFullStack(ServerLevel level, BlockPos pos) {
        BlockPos sourcePos = pos.above();
        IItemHandler source = level.getCapability(Capabilities.ItemHandler.BLOCK, sourcePos, Direction.DOWN);
        if (source != null) {
            for (int srcSlot = 0; srcSlot < source.getSlots(); srcSlot++) {
                ItemStack inSlot = source.getStackInSlot(srcSlot);
                if (inSlot.isEmpty()) {
                    continue;
                }
                int available = inSlot.getCount();
                ItemStack simulated = source.extractItem(srcSlot, available, true);
                if (simulated.isEmpty()) {
                    continue;
                }

                // Void filtered stacks directly from the source without needing buffer space
                if (matchesTrashFilter(simulated)) {
                    ItemStack voided = source.extractItem(srcSlot, simulated.getCount(), false);
                    return !voided.isEmpty();
                }

                int space = computeBufferSpaceFor(simulated);
                if (space <= 0) {
                    continue;
                }
                int toPull = Math.min(simulated.getCount(), space);
                ItemStack extracted = source.extractItem(srcSlot, toPull, false);
                if (!extracted.isEmpty()) {
                    insertIntoBuffer(extracted);
                    return true;
                }
            }
            return false;
        }

        // Fallback: pull dropped ItemEntity stacks above the hopper
        AABB pickupArea = new AABB(
            pos.getX(), pos.getY() + 0.5, pos.getZ(),
            pos.getX() + 1.0, pos.getY() + 2.0, pos.getZ() + 1.0
        );
        List<ItemEntity> entities = level.getEntitiesOfClass(
            ItemEntity.class, pickupArea, e -> e.isAlive() && !e.isRemoved() && !e.getItem().isEmpty()
        );
        for (ItemEntity entity : entities) {
            ItemStack entityStack = entity.getItem();
            if (matchesTrashFilter(entityStack)) {
                entity.discard();
                return true;
            }
            ItemStack remaining = insertIntoBuffer(entityStack.copy());
            if (remaining.getCount() < entityStack.getCount()) {
                if (remaining.isEmpty()) {
                    entity.discard();
                } else {
                    entity.setItem(remaining);
                }
                return true;
            }
        }
        return false;
    }

    private int computeBufferSpaceFor(ItemStack sample) {
        int maxStack = Math.min(sample.getMaxStackSize(), this.getMaxStackSize());
        int space = 0;
        for (int i = 0; i < BUFFER_SIZE; i++) {
            ItemStack existing = items.get(i);
            if (existing.isEmpty()) {
                space += maxStack;
            } else if (ItemStack.isSameItemSameComponents(existing, sample)) {
                space += Math.max(0, maxStack - existing.getCount());
            }
        }
        return space;
    }

    private ItemStack insertIntoBuffer(ItemStack stack) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack remaining = stack.copy();
        int maxStack = Math.min(remaining.getMaxStackSize(), this.getMaxStackSize());

        // Pass 1: merge with existing stacks
        for (int i = 0; i < BUFFER_SIZE && !remaining.isEmpty(); i++) {
            ItemStack existing = items.get(i);
            if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, remaining)) {
                int canAdd = Math.max(0, maxStack - existing.getCount());
                int add = Math.min(canAdd, remaining.getCount());
                if (add > 0) {
                    existing.grow(add);
                    remaining.shrink(add);
                }
            }
        }

        // Pass 2: fill empty slots
        for (int i = 0; i < BUFFER_SIZE && !remaining.isEmpty(); i++) {
            if (items.get(i).isEmpty()) {
                int add = Math.min(maxStack, remaining.getCount());
                items.set(i, remaining.split(add));
            }
        }
        return remaining;
    }

    public IItemHandler createItemHandler() {
        return new IItemHandler() {
            @Override
            public int getSlots() {
                return BUFFER_SIZE;
            }

            @Override
            public ItemStack getStackInSlot(int slot) {
                return (slot >= 0 && slot < BUFFER_SIZE) ? items.get(slot) : ItemStack.EMPTY;
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (stack.isEmpty() || slot < 0 || slot >= BUFFER_SIZE) {
                    return stack;
                }
                // Immediately void full matching trash stacks pushed in by hoppers or pipes
                if (matchesTrashFilter(stack)) {
                    if (!simulate) {
                        setChanged();
                    }
                    return ItemStack.EMPTY;
                }
                ItemStack existing = items.get(slot);
                int limit = Math.min(stack.getMaxStackSize(), getSlotLimit(slot));
                if (existing.isEmpty()) {
                    int add = Math.min(limit, stack.getCount());
                    if (!simulate) {
                        items.set(slot, stack.copyWithCount(add));
                        setChanged();
                    }
                    return add >= stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - add);
                }
                if (!ItemStack.isSameItemSameComponents(existing, stack)) {
                    return stack;
                }
                int space = Math.max(0, limit - existing.getCount());
                if (space <= 0) {
                    return stack;
                }
                int add = Math.min(space, stack.getCount());
                if (!simulate) {
                    existing.grow(add);
                    setChanged();
                }
                return add >= stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - add);
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                if (amount <= 0 || slot < 0 || slot >= BUFFER_SIZE) {
                    return ItemStack.EMPTY;
                }
                ItemStack existing = items.get(slot);
                if (existing.isEmpty()) {
                    return ItemStack.EMPTY;
                }
                int take = Math.min(amount, existing.getCount());
                ItemStack result = existing.copyWithCount(take);
                if (!simulate) {
                    existing.shrink(take);
                    if (existing.isEmpty()) {
                        items.set(slot, ItemStack.EMPTY);
                    }
                    setChanged();
                }
                return result;
            }

            @Override
            public int getSlotLimit(int slot) {
                return 64;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return slot >= 0 && slot < BUFFER_SIZE;
            }
        };
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("container.loottickets.trash_hopper");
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
        return BUFFER_SIZE;
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return new TrashHopperMenu(containerId, inventory, this, this.filterContainer);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.items = NonNullList.withSize(BUFFER_SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, this.items, registries);

        for (int i = 0; i < FILTER_SIZE; i++) {
            this.filterItems.set(i, ItemStack.EMPTY);
        }
        if (tag.contains("FilterItems")) {
            CompoundTag filterTag = tag.getCompound("FilterItems");
            ContainerHelper.loadAllItems(filterTag, this.filterItems, registries);
        }
        this.transferCooldown = Math.max(0, tag.getInt("TransferCooldown"));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, this.items, registries);
        CompoundTag filterTag = new CompoundTag();
        ContainerHelper.saveAllItems(filterTag, this.filterItems, registries);
        tag.put("FilterItems", filterTag);
        tag.putInt("TransferCooldown", this.transferCooldown);
    }
}
