package com.leclowndu93150.loottickets.item.container;

import com.leclowndu93150.loottickets.item.TicketBagItem;
import com.leclowndu93150.loottickets.registry.ModItems;
import com.leclowndu93150.loottickets.registry.ModMenuTypes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class TicketBagMenu extends AbstractContainerMenu {

    public static final int LOCK_TOGGLE_BUTTON_BASE = 100;
    private static final int LOCK_BITS_PER_CHUNK = 14;
    private static final int LOCK_CHUNK_COUNT = (TicketBagItem.SLOTS_PER_PAGE + LOCK_BITS_PER_CHUNK - 1) / LOCK_BITS_PER_CHUNK;

    private final TicketBagContainer container;
    private final int blockedSlot;
    private final boolean isClient;
    private int currentPage = 0;
    private final int[] syncedCategoryUsedSlots = new int[TicketBagItem.PAGE_COUNT];
    private final int[] syncedLockedChunks = new int[LOCK_CHUNK_COUNT];

    public TicketBagMenu(int containerId, Inventory playerInventory, int slotIndex) {
        this(containerId, playerInventory, ItemStack.EMPTY, slotIndex);
    }

    public TicketBagMenu(int containerId, Inventory playerInventory, ItemStack bagStack, int slotIndex) {
        super(ModMenuTypes.TICKET_BAG_MENU.get(), containerId);
        this.blockedSlot = slotIndex;
        this.isClient = playerInventory.player.level().isClientSide;

        if (bagStack.isEmpty()) {
            this.container = new TicketBagContainer(new ItemStack(ModItems.TICKET_BAG.get()));
        } else {
            this.container = new TicketBagContainer(bagStack);
        }

        // Sync active category tab between server and client
        this.addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return TicketBagMenu.this.currentPage;
            }

            @Override
            public void set(int value) {
                TicketBagMenu.this.currentPage = Math.max(0, Math.min(TicketBagItem.PAGE_COUNT - 1, value));
            }
        });

        // Sync per-category used slot counts for header and tab tooltips
        for (TicketBagItem.Category category : TicketBagItem.Category.values()) {
            final int idx = category.pageIndex;
            this.addDataSlot(new DataSlot() {
                @Override
                public int get() {
                    return TicketBagMenu.this.container.getUsedSlotCount(category);
                }

                @Override
                public void set(int value) {
                    TicketBagMenu.this.syncedCategoryUsedSlots[idx] = value;
                }
            });
        }

        // Sync active page's 54 slot lock flags using 4 DataSlots of 14 bits each (safe within signed 16-bit wire shorts)
        for (int c = 0; c < LOCK_CHUNK_COUNT; c++) {
            final int chunk = c;
            this.addDataSlot(new DataSlot() {
                @Override
                public int get() {
                    int bits = 0;
                    int pageOffset = TicketBagMenu.this.currentPage * TicketBagItem.SLOTS_PER_PAGE;
                    int startLocal = chunk * LOCK_BITS_PER_CHUNK;
                    int endLocal = Math.min(TicketBagItem.SLOTS_PER_PAGE, startLocal + LOCK_BITS_PER_CHUNK);
                    for (int local = startLocal; local < endLocal; local++) {
                        if (TicketBagMenu.this.container.isSlotLocked(pageOffset + local)) {
                            bits |= (1 << (local - startLocal));
                        }
                    }
                    return bits;
                }

                @Override
                public void set(int value) {
                    TicketBagMenu.this.syncedLockedChunks[chunk] = value;
                }
            });
        }

        // On the client, the dummy container only mirrors the 54 synced visible slots (0..53),
        // so map client backing slots to page 0 to avoid content-vs-data packet ordering issues when switching tabs.
        java.util.function.IntSupplier backingPageSupplier = this.isClient ? () -> 0 : this::getCurrentPage;

        // 54 visible bag slots backed by the active category tab (Chests / Mobs / Spawners -> 162 total slots)
        for (int row = 0; row < 6; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new TicketBagSlot(
                    container, col + row * 9, backingPageSupplier, this::getCurrentPage,
                    8 + col * 18, 19 + row * 18
                ));
            }
        }

        int playerInvY = 141;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, playerInvY + row * 18));
            }
        }

        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, playerInvY + 58));
        }
    }

    public int getCurrentPage() {
        return this.currentPage;
    }

    public TicketBagItem.Category getCurrentCategory() {
        return TicketBagItem.Category.byIndex(this.currentPage);
    }

    public int getCategoryUsedSlots(TicketBagItem.Category category) {
        return this.isClient
            ? this.syncedCategoryUsedSlots[category.pageIndex]
            : this.container.getUsedSlotCount(category);
    }

    public boolean isVisibleSlotLocked(int localSlot) {
        if (localSlot < 0 || localSlot >= TicketBagItem.SLOTS_PER_PAGE) {
            return false;
        }
        if (this.isClient) {
            int chunk = localSlot / LOCK_BITS_PER_CHUNK;
            int bit = localSlot % LOCK_BITS_PER_CHUNK;
            return (this.syncedLockedChunks[chunk] & (1 << bit)) != 0;
        }
        return this.container.isSlotLocked(this.currentPage * TicketBagItem.SLOTS_PER_PAGE + localSlot);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id >= 0 && id < TicketBagItem.PAGE_COUNT) {
            this.currentPage = id;
            this.broadcastFullState();
            return true;
        }
        if (id >= LOCK_TOGGLE_BUTTON_BASE && id < LOCK_TOGGLE_BUTTON_BASE + TicketBagItem.SLOTS_PER_PAGE) {
            int localSlot = id - LOCK_TOGGLE_BUTTON_BASE;
            int actualSlot = this.currentPage * TicketBagItem.SLOTS_PER_PAGE + localSlot;
            if (!this.container.getItem(actualSlot).isEmpty()) {
                this.container.toggleSlotLocked(actualSlot);
                this.broadcastChanges();
            }
            return true;
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        ItemStack itemstack = ItemStack.EMPTY;
        Slot slot = this.slots.get(slotIndex);

        if (slot != null && slot.hasItem()) {
            ItemStack slotItem = slot.getItem();
            itemstack = slotItem.copy();

            if (slotIndex < TicketBagItem.SLOTS_PER_PAGE) {
                if (!this.moveItemStackTo(slotItem, TicketBagItem.SLOTS_PER_PAGE, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (!TicketBagItem.isValidBagTicket(slotItem)) {
                    return ItemStack.EMPTY;
                }
                // Automatically file into the ticket's matching category tab (Chests / Mobs / Spawners)
                int before = slotItem.getCount();
                ItemStack remainder = this.container.tryInsert(slotItem);
                if (remainder.getCount() == before) {
                    return ItemStack.EMPTY;
                }
                if (remainder.isEmpty()) {
                    slot.setByPlayer(ItemStack.EMPTY);
                } else {
                    slot.setByPlayer(remainder);
                }
                this.broadcastChanges();
                return itemstack;
            }

            if (slotItem.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }

        return itemstack;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void broadcastChanges() {
        container.reloadFromStack();
        super.broadcastChanges();
    }

    @Override
    protected boolean moveItemStackTo(ItemStack stack, int startIndex, int endIndex, boolean reverseDirection) {
        if (startIndex < TicketBagItem.SLOTS_PER_PAGE) {
            if (!TicketBagItem.isValidBagTicket(stack)) {
                return false;
            }
        }
        return super.moveItemStackTo(stack, startIndex, endIndex, reverseDirection);
    }

    @Override
    public void clicked(int slotId, int button, net.minecraft.world.inventory.ClickType clickType, Player player) {
        if (slotId >= 0 && slotId < this.slots.size()) {
            Slot slot = this.slots.get(slotId);
            int actualSlot = slot.getSlotIndex();
            if (slot.container == player.getInventory() && actualSlot == blockedSlot) {
                return;
            }
        }
        super.clicked(slotId, button, clickType, player);
    }
}
