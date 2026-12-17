package com.leclowndu93150.loottickets.item.container;

import com.leclowndu93150.loottickets.item.TicketBagItem;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

public class TicketBagContainer implements Container {

    private final ItemStack bagStack;
    private final NonNullList<ItemStack> items;

    public TicketBagContainer(ItemStack bagStack) {
        this.bagStack = bagStack;
        this.items = NonNullList.withSize(TicketBagItem.CONTAINER_SIZE, ItemStack.EMPTY);
        loadFromStack();
    }

    private void loadFromStack() {
        ItemContainerContents contents = bagStack.get(ModDataComponents.BAG_CONTENTS.get());
        if (contents != null) {
            contents.copyInto(items);
            migrateMisplacedTickets();
        }
    }

    /**
     * Save-compatible migration: moves any tickets from older single-page 54-slot saves
     * (or mismatched indices) into their dedicated Chests/Mobs/Spawners page without losing items.
     */
    private void migrateMisplacedTickets() {
        boolean changed = false;
        java.util.Set<Integer> locked = new java.util.LinkedHashSet<>(TicketBagItem.getLockedSlots(bagStack));
        boolean lockedChanged = false;
        for (int i = 0; i < items.size(); i++) {
            ItemStack stack = items.get(i);
            if (stack.isEmpty()) {
                if (locked.remove(i)) {
                    lockedChanged = true;
                }
                continue;
            }
            TicketBagItem.Category category = TicketBagItem.getCategory(stack);
            if (category == null) {
                continue;
            }
            if (i >= category.startSlot() && i < category.endSlot()) {
                continue;
            }

            boolean wasLocked = locked.remove(i);
            if (wasLocked) {
                lockedChanged = true;
            }
            ItemStack toMove = stack.copy();
            int placedSlot = insertIntoRangeTrackingSlot(toMove, category.startSlot(), category.endSlot());
            if (placedSlot >= 0) {
                items.set(i, toMove.isEmpty() ? ItemStack.EMPTY : toMove);
                changed = true;
                if (wasLocked) {
                    locked.add(placedSlot);
                }
            } else if (wasLocked) {
                locked.add(i);
            }
        }
        if (lockedChanged) {
            TicketBagItem.setLockedSlots(bagStack, locked);
        }
        if (changed) {
            saveToStack();
        }
    }

    public void reloadFromStack() {
        for (int i = 0; i < items.size(); i++) {
            items.set(i, ItemStack.EMPTY);
        }
        loadFromStack();
    }

    private void saveToStack() {
        bagStack.set(ModDataComponents.BAG_CONTENTS.get(), ItemContainerContents.fromItems(items));
    }

    public boolean isSlotLocked(int slot) {
        return TicketBagItem.isSlotLocked(bagStack, slot);
    }

    public void setSlotLocked(int slot, boolean locked) {
        if (locked && (slot < 0 || slot >= items.size() || items.get(slot).isEmpty())) {
            return;
        }
        TicketBagItem.setSlotLocked(bagStack, slot, locked);
    }

    public void toggleSlotLocked(int slot) {
        if (slot < 0 || slot >= items.size() || items.get(slot).isEmpty()) {
            return;
        }
        TicketBagItem.toggleSlotLocked(bagStack, slot);
    }

    public int getUsedSlotCount(TicketBagItem.Category category) {
        int used = 0;
        int start = category.startSlot();
        int end = category.endSlot();
        for (int i = start; i < end; i++) {
            if (!items.get(i).isEmpty()) {
                used++;
            }
        }
        return used;
    }

    @Override
    public int getContainerSize() {
        return TicketBagItem.CONTAINER_SIZE;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack result = ContainerHelper.removeItem(items, slot, amount);
        if (!result.isEmpty()) {
            if (items.get(slot).isEmpty()) {
                TicketBagItem.setSlotLocked(bagStack, slot, false);
            }
            saveToStack();
        }
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack result = ContainerHelper.takeItem(items, slot);
        if (items.get(slot).isEmpty()) {
            TicketBagItem.setSlotLocked(bagStack, slot, false);
        }
        saveToStack();
        return result;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        if (stack.getCount() > getMaxStackSize()) {
            stack.setCount(getMaxStackSize());
        }
        if (stack.isEmpty()) {
            TicketBagItem.setSlotLocked(bagStack, slot, false);
        }
        saveToStack();
    }

    @Override
    public void setChanged() {
        saveToStack();
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void clearContent() {
        items.clear();
        TicketBagItem.setLockedSlots(bagStack, java.util.Collections.emptySet());
        saveToStack();
    }

    private int insertIntoRangeTrackingSlot(ItemStack toInsert, int startSlot, int endSlot) {
        // Pass 1: Merge into existing matching stacks inside this category page
        for (int i = startSlot; i < endSlot; i++) {
            ItemStack slotStack = items.get(i);
            if (!slotStack.isEmpty() && ItemStack.isSameItemSameComponents(slotStack, toInsert)) {
                int space = slotStack.getMaxStackSize() - slotStack.getCount();
                if (space > 0) {
                    int toTransfer = Math.min(space, toInsert.getCount());
                    slotStack.grow(toTransfer);
                    toInsert.shrink(toTransfer);
                    if (toInsert.isEmpty()) {
                        return i;
                    }
                }
            }
        }

        // Pass 2: Place remainder into the first empty slot inside this category page
        for (int i = startSlot; i < endSlot; i++) {
            if (items.get(i).isEmpty()) {
                items.set(i, toInsert.copy());
                toInsert.setCount(0);
                return i;
            }
        }

        return -1;
    }

    private ItemStack insertIntoRange(ItemStack toInsert, int startSlot, int endSlot) {
        // Pass 1: Merge into existing matching stacks inside this category page
        for (int i = startSlot; i < endSlot; i++) {
            ItemStack slotStack = items.get(i);
            if (!slotStack.isEmpty() && ItemStack.isSameItemSameComponents(slotStack, toInsert)) {
                int space = slotStack.getMaxStackSize() - slotStack.getCount();
                if (space > 0) {
                    int toTransfer = Math.min(space, toInsert.getCount());
                    slotStack.grow(toTransfer);
                    toInsert.shrink(toTransfer);
                    if (toInsert.isEmpty()) {
                        return ItemStack.EMPTY;
                    }
                }
            }
        }

        // Pass 2: Place remainder into the first empty slot inside this category page
        for (int i = startSlot; i < endSlot; i++) {
            if (items.get(i).isEmpty()) {
                items.set(i, toInsert.copy());
                toInsert.setCount(0);
                return ItemStack.EMPTY;
            }
        }

        return toInsert;
    }

    public ItemStack tryInsert(ItemStack toInsert) {
        if (toInsert.isEmpty()) {
            return ItemStack.EMPTY;
        }

        TicketBagItem.Category category = TicketBagItem.getCategory(toInsert);
        if (category == null) {
            return toInsert;
        }

        int before = toInsert.getCount();
        ItemStack remainder = insertIntoRange(toInsert, category.startSlot(), category.endSlot());
        if (remainder.getCount() != before) {
            saveToStack();
        }
        return remainder;
    }
}
