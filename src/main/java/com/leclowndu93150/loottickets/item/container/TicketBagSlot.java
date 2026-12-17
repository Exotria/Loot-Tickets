package com.leclowndu93150.loottickets.item.container;

import com.leclowndu93150.loottickets.item.TicketBagItem;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.function.IntSupplier;

/**
 * Category-paged slot for the 162-slot Ticket Bag (Chests, Mobs, Spawners x 54 slots).
 * Delegates container reads/writes to the backing slot index and validates drops against the active category tab.
 */
public class TicketBagSlot extends Slot {

    private final int localIndex;
    private final IntSupplier backingPageSupplier;
    private final IntSupplier activeCategorySupplier;

    public TicketBagSlot(Container container, int localIndex, IntSupplier backingPageSupplier,
                         IntSupplier activeCategorySupplier, int x, int y) {
        super(container, localIndex, x, y);
        this.localIndex = localIndex;
        this.backingPageSupplier = backingPageSupplier;
        this.activeCategorySupplier = activeCategorySupplier;
    }

    public int getActualSlotIndex() {
        int page = Math.max(0, Math.min(TicketBagItem.PAGE_COUNT - 1, this.backingPageSupplier.getAsInt()));
        return page * TicketBagItem.SLOTS_PER_PAGE + this.localIndex;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        TicketBagItem.Category stackCategory = TicketBagItem.getCategory(stack);
        if (stackCategory == null) {
            return false;
        }
        TicketBagItem.Category activeCategory = TicketBagItem.Category.byIndex(this.activeCategorySupplier.getAsInt());
        return stackCategory == activeCategory;
    }

    @Override
    public ItemStack getItem() {
        return this.container.getItem(getActualSlotIndex());
    }

    @Override
    public void set(ItemStack stack) {
        this.container.setItem(getActualSlotIndex(), stack);
        this.setChanged();
    }

    @Override
    public void setByPlayer(ItemStack newStack, ItemStack oldStack) {
        this.set(newStack);
    }

    @Override
    public ItemStack remove(int amount) {
        return this.container.removeItem(getActualSlotIndex(), amount);
    }

    @Override
    public int getContainerSlot() {
        return getActualSlotIndex();
    }
}
