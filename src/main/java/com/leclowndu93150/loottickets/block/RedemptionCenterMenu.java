package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.component.LootTicketData;
import com.leclowndu93150.loottickets.item.TicketBagItem;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import com.leclowndu93150.loottickets.registry.ModItems;
import com.leclowndu93150.loottickets.registry.ModMenuTypes;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class RedemptionCenterMenu extends AbstractContainerMenu {

    private static final int REDEEM_SLOT_COUNT = 27;
    private static final int PLAYER_INV_START = REDEEM_SLOT_COUNT;
    private static final int PLAYER_INV_END = PLAYER_INV_START + 36;

    private final Container container;
    private int clientBagRedeemMask = TicketBagItem.Category.defaultRedeemMask();

    public RedemptionCenterMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, new SimpleContainer(28));
    }

    public RedemptionCenterMenu(int containerId, Inventory playerInventory, Container container) {
        super(ModMenuTypes.REDEMPTION_CENTER_MENU.get(), containerId);
        this.container = container;
        container.startOpen(playerInventory.player);

        this.addDataSlot(new DataSlot() {
            @Override
            public int get() {
                if (RedemptionCenterMenu.this.container instanceof RedemptionCenterBlockEntity be) {
                    return be.getBagRedeemMask();
                }
                return RedemptionCenterMenu.this.clientBagRedeemMask;
            }

            @Override
            public void set(int value) {
                RedemptionCenterMenu.this.clientBagRedeemMask = value & TicketBagItem.Category.defaultRedeemMask();
            }
        });

        int k = (3 - 4) * 18;

        // Slots 0..26: Redeem container slots (slot 0 = ticket/bag input, 1..26 = outputs)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int slotIndex = col + row * 9;
                if (slotIndex == 0) {
                    this.addSlot(new RedemptionCenterTicketSlot(
                        container, slotIndex, 8 + col * 18, 18 + row * 18,
                        () -> true
                    ));
                } else {
                    this.addSlot(new RedemptionCenterOutputSlot(
                        container, slotIndex, 8 + col * 18, 18 + row * 18,
                        () -> true
                    ));
                }
            }
        }

        // Slots 27..53: Player main inventory
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 103 + row * 18 + k));
            }
        }

        // Slots 54..62: Player hotbar
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 161 + k));
        }
    }

    public int getBagRedeemMask() {
        if (this.container instanceof RedemptionCenterBlockEntity be) {
            return be.getBagRedeemMask();
        }
        return this.clientBagRedeemMask;
    }

    public boolean isBagCategoryEnabled(TicketBagItem.Category category) {
        if (category == null || !category.redeemable) {
            return false;
        }
        return (getBagRedeemMask() & category.bitMask()) != 0;
    }

    public void toggleBagRedeemCategory(int categoryPageIndex) {
        TicketBagItem.Category[] categories = TicketBagItem.Category.values();
        if (categoryPageIndex < 0 || categoryPageIndex >= categories.length) {
            return;
        }
        TicketBagItem.Category category = categories[categoryPageIndex];
        if (!category.redeemable) {
            return;
        }
        if (this.container instanceof RedemptionCenterBlockEntity be) {
            be.toggleBagRedeemCategory(categoryPageIndex);
            this.clientBagRedeemMask = be.getBagRedeemMask();
        } else {
            this.clientBagRedeemMask = (this.clientBagRedeemMask ^ category.bitMask()) & TicketBagItem.Category.defaultRedeemMask();
        }
        this.broadcastChanges();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        ItemStack itemstack = ItemStack.EMPTY;
        Slot slot = this.slots.get(slotIndex);

        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack slotItem = slot.getItem();
        itemstack = slotItem.copy();

        if (slotIndex < REDEEM_SLOT_COUNT) {
            if (!this.moveItemStackTo(slotItem, PLAYER_INV_START, PLAYER_INV_END, true)) {
                return ItemStack.EMPTY;
            }
        } else if (slotIndex >= PLAYER_INV_START && slotIndex < PLAYER_INV_END) {
            if (isRedeemableInput(slotItem)) {
                if (!this.moveItemStackTo(slotItem, 0, 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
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

        return itemstack;
    }

    private boolean isRedeemableInput(ItemStack stack) {
        if (com.leclowndu93150.loottickets.item.LootTicketItem.isAnyLootTicket(stack) && stack.has(ModDataComponents.LOOT_TICKET_DATA.get())) {
            return true;
        }
        return stack.is(ModItems.TICKET_BAG.get()) && TicketBagItem.hasRedeemableLootTickets(stack);
    }

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.container.stopOpen(player);
    }

    public boolean isBlocked() {
        ItemStack ticketStack = container.getItem(0);
        if (ticketStack.isEmpty()) {
            return false;
        }

        if (ticketStack.is(ModItems.TICKET_BAG.get())
                && !TicketBagItem.hasRedeemableLootTickets(ticketStack, getBagRedeemMask())) {
            return false;
        }

        for (int i = 1; i < container.getContainerSize(); i++) {
            if (!container.getItem(i).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public boolean isBlacklisted() {
        ItemStack ticketStack = container.getItem(0);
        if (ticketStack.isEmpty()) {
            return false;
        }

        LootTicketData data = ticketStack.get(ModDataComponents.LOOT_TICKET_DATA.get());
        if (data == null) {
            return false;
        }

        return !Config.isLootTableRedeemable(data.lootTable().location());
    }
}
