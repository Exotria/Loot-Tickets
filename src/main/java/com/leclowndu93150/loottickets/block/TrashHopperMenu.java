package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.registry.ModMenuTypes;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Menu for the Filtered Trash Hopper: 5 real buffer slots + 18 ghost filter slots + player inventory.
 */
public class TrashHopperMenu extends AbstractContainerMenu {

    public static final int BUFFER_SLOT_X = 44;
    public static final int BUFFER_SLOT_Y = 20;
    public static final int FILTER_SLOT_X = 8;
    public static final int FILTER_SLOT_Y = 56;

    public static final int BUFFER_START = 0;
    public static final int BUFFER_END = TrashHopperBlockEntity.BUFFER_SIZE;
    public static final int FILTER_START = BUFFER_END;
    public static final int FILTER_END = FILTER_START + TrashHopperBlockEntity.FILTER_SIZE;
    private static final int PLAYER_INV_START = FILTER_END;
    private static final int PLAYER_INV_END = PLAYER_INV_START + 36;

    private final Container bufferContainer;
    private final Container filterContainer;

    public TrashHopperMenu(int containerId, Inventory playerInventory) {
        this(
            containerId,
            playerInventory,
            new SimpleContainer(TrashHopperBlockEntity.BUFFER_SIZE),
            new SimpleContainer(TrashHopperBlockEntity.FILTER_SIZE)
        );
    }

    public TrashHopperMenu(int containerId, Inventory playerInventory, Container bufferContainer, Container filterContainer) {
        super(ModMenuTypes.TRASH_HOPPER_MENU.get(), containerId);
        this.bufferContainer = bufferContainer;
        this.filterContainer = filterContainer;
        bufferContainer.startOpen(playerInventory.player);

        // Slots 0..4: real hopper buffer slots
        for (int i = 0; i < TrashHopperBlockEntity.BUFFER_SIZE; i++) {
            this.addSlot(new Slot(bufferContainer, i, BUFFER_SLOT_X + i * 18, BUFFER_SLOT_Y));
        }

        // Slots 5..22: 2x9 ghost filter slots
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new GhostFilterSlot(
                    filterContainer,
                    col + row * 9,
                    FILTER_SLOT_X + col * 18,
                    FILTER_SLOT_Y + row * 18
                ));
            }
        }

        // Slots 23..49: Player main inventory
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 106 + row * 18));
            }
        }

        // Slots 50..58: Player hotbar
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 164));
        }
    }

    public void clearFilter() {
        if (this.bufferContainer instanceof TrashHopperBlockEntity hopper) {
            hopper.clearFilter();
        } else {
            for (int i = 0; i < TrashHopperBlockEntity.FILTER_SIZE; i++) {
                this.filterContainer.setItem(i, ItemStack.EMPTY);
            }
        }
        this.broadcastChanges();
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return !(slot instanceof GhostFilterSlot) && super.canDragTo(slot);
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (slotId >= FILTER_START && slotId < FILTER_END) {
            Slot slot = this.slots.get(slotId);
            if (button == 1 || clickType == ClickType.QUICK_MOVE || getCarried().isEmpty()) {
                slot.set(ItemStack.EMPTY);
            } else {
                slot.set(getCarried().copyWithCount(1));
            }
            this.broadcastChanges();
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (slotIndex >= FILTER_START && slotIndex < FILTER_END) {
            return ItemStack.EMPTY;
        }
        Slot slot = this.slots.get(slotIndex);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack slotItem = slot.getItem();
        ItemStack copy = slotItem.copy();

        if (slotIndex < BUFFER_END) {
            if (!this.moveItemStackTo(slotItem, PLAYER_INV_START, PLAYER_INV_END, true)) {
                return ItemStack.EMPTY;
            }
        } else if (slotIndex >= PLAYER_INV_START && slotIndex < PLAYER_INV_END) {
            if (!this.moveItemStackTo(slotItem, BUFFER_START, BUFFER_END, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            return ItemStack.EMPTY;
        }

        if (slotItem.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.bufferContainer.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.bufferContainer.stopOpen(player);
    }

    public static class GhostFilterSlot extends Slot {
        public GhostFilterSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }
}
