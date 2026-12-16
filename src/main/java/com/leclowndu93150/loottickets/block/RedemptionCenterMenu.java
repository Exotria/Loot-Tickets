package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.component.LootTicketData;
import com.leclowndu93150.loottickets.item.TicketBagItem;
import com.leclowndu93150.loottickets.network.ClientPrizeTradeCache;
import com.leclowndu93150.loottickets.prize.PrizeTrade;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import com.leclowndu93150.loottickets.registry.ModItems;
import com.leclowndu93150.loottickets.registry.ModMenuTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class RedemptionCenterMenu extends AbstractContainerMenu {

    public static final int TAB_REDEEM = 0;
    public static final int TAB_PRIZES = 1;

    public static final int PRIZE_INPUT_SLOT_X = 26;
    public static final int PRIZE_INPUT_SLOT_Y = 36;
    public static final int PRIZE_OUTPUT_SLOT_X = 115;
    public static final int PRIZE_OUTPUT_SLOT_Y = 36;

    private static final int REDEEM_SLOT_COUNT = 27;
    private static final int PLAYER_INV_START = REDEEM_SLOT_COUNT;
    private static final int PLAYER_INV_END = PLAYER_INV_START + 36;
    public static final int PRIZE_INPUT_SLOT_INDEX = PLAYER_INV_END;
    public static final int PRIZE_OUTPUT_SLOT_INDEX = PLAYER_INV_END + 1;

    private final Container container;
    private final Level level;
    private final DataSlot activeTabData = DataSlot.standalone();
    private final DataSlot selectedTradeData = DataSlot.standalone();

    private final Container prizeInputContainer = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            RedemptionCenterMenu.this.slotsChanged(this);
        }
    };
    private final ResultContainer prizeResultContainer = new ResultContainer();

    private long lastSoundTime = 0L;

    public RedemptionCenterMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, new SimpleContainer(28));
    }

    public RedemptionCenterMenu(int containerId, Inventory playerInventory, Container container) {
        super(ModMenuTypes.REDEMPTION_CENTER_MENU.get(), containerId);
        this.container = container;
        this.level = playerInventory.player.level();
        container.startOpen(playerInventory.player);

        this.activeTabData.set(TAB_REDEEM);
        this.selectedTradeData.set(-1);
        this.addDataSlot(this.activeTabData);
        this.addDataSlot(this.selectedTradeData);

        int k = (3 - 4) * 18;

        // Slots 0..26: Redeem tab container slots
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int slotIndex = col + row * 9;
                if (slotIndex == 0) {
                    this.addSlot(new RedemptionCenterTicketSlot(
                        container, slotIndex, 8 + col * 18, 18 + row * 18,
                        () -> this.activeTabData.get() == TAB_REDEEM
                    ));
                } else {
                    this.addSlot(new RedemptionCenterOutputSlot(
                        container, slotIndex, 8 + col * 18, 18 + row * 18,
                        () -> this.activeTabData.get() == TAB_REDEEM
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

        // Slot 63: Prize Exchange ticket/bag input slot (accepts Loot Tickets, Spawner Tickets, and Ticket Bags)
        this.addSlot(new RedemptionCenterTicketSlot(
            this.prizeInputContainer, 0, PRIZE_INPUT_SLOT_X, PRIZE_INPUT_SLOT_Y,
            () -> this.activeTabData.get() == TAB_PRIZES, true
        ));

        // Slot 64: Prize Exchange output slot
        this.addSlot(new Slot(this.prizeResultContainer, 0, PRIZE_OUTPUT_SLOT_X, PRIZE_OUTPUT_SLOT_Y) {
            @Override
            public boolean isActive() {
                return RedemptionCenterMenu.this.activeTabData.get() == TAB_PRIZES;
            }

            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) {
                PrizeTrade trade = RedemptionCenterMenu.this.getSelectedPrizeTrade();
                return trade != null && trade.canAfford(RedemptionCenterMenu.this.prizeInputContainer.getItem(0));
            }

            @Override
            public void onTake(Player player, ItemStack stack) {
                stack.onCraftedBy(player.level(), player, stack.getCount());
                PrizeTrade trade = RedemptionCenterMenu.this.getSelectedPrizeTrade();
                ItemStack inputStack = RedemptionCenterMenu.this.prizeInputContainer.getItem(0);

                if (trade != null && trade.consumeTickets(inputStack)) {
                    if (inputStack.isEmpty()) {
                        RedemptionCenterMenu.this.prizeInputContainer.setItem(0, ItemStack.EMPTY);
                    }
                    RedemptionCenterMenu.this.prizeInputContainer.setChanged();

                    if (!player.level().isClientSide) {
                        long now = player.level().getGameTime();
                        if (RedemptionCenterMenu.this.lastSoundTime != now) {
                            player.level().playSound(
                                null, player.blockPosition(),
                                SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS,
                                0.8F, 1.15F
                            );
                            RedemptionCenterMenu.this.lastSoundTime = now;
                        }
                    }
                } else {
                    RedemptionCenterMenu.this.updatePrizeResultSlot();
                }

                super.onTake(player, stack);
            }
        });
    }

    public int getActiveTab() {
        return this.activeTabData.get();
    }

    public void setActiveTab(int tab) {
        if (tab == TAB_PRIZES && !isPrizeTabEnabled()) {
            tab = TAB_REDEEM;
        }
        if (tab != TAB_REDEEM && tab != TAB_PRIZES) {
            return;
        }
        this.activeTabData.set(tab);
        if (tab == TAB_PRIZES) {
            refreshPrizeSelectionAndResult();
        }
        this.broadcastChanges();
    }

    public int getSelectedTradeIndex() {
        return this.selectedTradeData.get();
    }

    public void selectPrizeTrade(int index) {
        List<PrizeTrade> trades = getAllPrizeTrades();
        if (index < -1 || index >= trades.size()) {
            index = -1;
        }
        this.selectedTradeData.set(index);
        updatePrizeResultSlot();
        this.broadcastChanges();
    }

    public boolean isPrizeTabEnabled() {
        return level.isClientSide ? ClientPrizeTradeCache.isEnabled() : Config.enablePrizeTrades;
    }

    public List<PrizeTrade> getAllPrizeTrades() {
        return level.isClientSide ? ClientPrizeTradeCache.getPrizeTrades() : Config.prizeTrades;
    }

    public ItemStack getPrizeInputStack() {
        return this.prizeInputContainer.getItem(0);
    }

    @Nullable
    public PrizeTrade getSelectedPrizeTrade() {
        int index = this.selectedTradeData.get();
        List<PrizeTrade> trades = getAllPrizeTrades();
        if (index < 0 || index >= trades.size()) {
            return null;
        }
        return trades.get(index);
    }

    public List<Integer> getEligibleTradeIndices() {
        List<PrizeTrade> trades = getAllPrizeTrades();
        ItemStack input = getPrizeInputStack();
        List<Integer> eligible = new ArrayList<>();
        if (input.isEmpty()) {
            return eligible;
        }
        for (int i = 0; i < trades.size(); i++) {
            PrizeTrade trade = trades.get(i);
            if (trade.canAfford(input) && !trade.createOutputStack(level.registryAccess()).isEmpty()) {
                eligible.add(i);
            }
        }
        return eligible;
    }

    public List<Integer> getVisibleTradeIndices(boolean showAll) {
        List<PrizeTrade> trades = getAllPrizeTrades();
        ItemStack input = getPrizeInputStack();
        List<Integer> affordable = new ArrayList<>();
        List<Integer> unaffordable = new ArrayList<>();

        for (int i = 0; i < trades.size(); i++) {
            PrizeTrade trade = trades.get(i);
            if (trade.createOutputStack(level.registryAccess()).isEmpty()) {
                continue;
            }
            if (!input.isEmpty() && trade.canAfford(input)) {
                affordable.add(i);
            } else if (showAll) {
                unaffordable.add(i);
            }
        }

        if (showAll) {
            affordable.addAll(unaffordable);
        }
        return affordable;
    }

    public void onPrizeTradesUpdated() {
        if (!isPrizeTabEnabled() && this.activeTabData.get() == TAB_PRIZES) {
            this.activeTabData.set(TAB_REDEEM);
        }
        refreshPrizeSelectionAndResult();
    }

    @Override
    public void slotsChanged(Container changedContainer) {
        super.slotsChanged(changedContainer);
        if (changedContainer == this.prizeInputContainer) {
            refreshPrizeSelectionAndResult();
        }
    }

    private void refreshPrizeSelectionAndResult() {
        List<PrizeTrade> trades = getAllPrizeTrades();
        int current = this.selectedTradeData.get();
        ItemStack input = getPrizeInputStack();

        if (input.isEmpty()) {
            this.selectedTradeData.set(-1);
            updatePrizeResultSlot();
            return;
        }

        if (current >= trades.size()) {
            current = -1;
            this.selectedTradeData.set(-1);
        }

        boolean currentAffordable = current >= 0
            && trades.get(current).canAfford(input)
            && !trades.get(current).createOutputStack(level.registryAccess()).isEmpty();

        if (!currentAffordable) {
            List<Integer> eligible = getEligibleTradeIndices();
            if (!eligible.isEmpty()) {
                this.selectedTradeData.set(eligible.get(0));
            }
        }

        updatePrizeResultSlot();
    }

    private void updatePrizeResultSlot() {
        PrizeTrade trade = getSelectedPrizeTrade();
        ItemStack input = getPrizeInputStack();

        if (trade != null && trade.canAfford(input)) {
            ItemStack output = trade.createOutputStack(level.registryAccess());
            this.prizeResultContainer.setItem(0, output);
        } else {
            this.prizeResultContainer.setItem(0, ItemStack.EMPTY);
        }
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != this.prizeResultContainer && super.canTakeItemForPickAll(stack, slot);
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

        if (this.activeTabData.get() == TAB_PRIZES) {
            if (slotIndex == PRIZE_OUTPUT_SLOT_INDEX) {
                PrizeTrade trade = getSelectedPrizeTrade();
                if (trade == null || !trade.canAfford(getPrizeInputStack())) {
                    return ItemStack.EMPTY;
                }
                if (!canFitEntireStack(slotItem, PLAYER_INV_START, PLAYER_INV_END)) {
                    return ItemStack.EMPTY;
                }

                ItemStack claimed = slotItem.copy();
                if (!this.moveItemStackTo(slotItem, PLAYER_INV_START, PLAYER_INV_END, true)) {
                    return ItemStack.EMPTY;
                }

                slot.onQuickCraft(slotItem, claimed);
                slot.setByPlayer(ItemStack.EMPTY);
                slot.setChanged();
                slot.onTake(player, claimed);
                this.broadcastChanges();
                return claimed;
            } else if (slotIndex == PRIZE_INPUT_SLOT_INDEX) {
                if (!this.moveItemStackTo(slotItem, PLAYER_INV_START, PLAYER_INV_END, true)) {
                    return ItemStack.EMPTY;
                }
            } else if (slotIndex >= PLAYER_INV_START && slotIndex < PLAYER_INV_END) {
                if (isPrizeInput(slotItem)) {
                    if (!this.moveItemStackTo(slotItem, PRIZE_INPUT_SLOT_INDEX, PRIZE_INPUT_SLOT_INDEX + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else {
                    return ItemStack.EMPTY;
                }
            } else {
                return ItemStack.EMPTY;
            }
        } else {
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
        }

        if (slotItem.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }

        return itemstack;
    }

    private boolean isRedeemableInput(ItemStack stack) {
        if (stack.is(ModItems.LOOT_TICKET.get()) && stack.has(ModDataComponents.LOOT_TICKET_DATA.get())) {
            return true;
        }
        return stack.is(ModItems.TICKET_BAG.get()) && TicketBagItem.hasRedeemableLootTickets(stack);
    }

    private boolean isPrizeInput(ItemStack stack) {
        if (TicketBagItem.isValidBagTicket(stack)) {
            return true;
        }
        return stack.is(ModItems.TICKET_BAG.get()) && TicketBagItem.getTicketCount(stack) > 0;
    }

    private boolean canFitEntireStack(ItemStack stack, int startSlot, int endSlot) {
        int remaining = stack.getCount();
        for (int i = startSlot; i < endSlot && remaining > 0; i++) {
            Slot targetSlot = this.slots.get(i);
            ItemStack existing = targetSlot.getItem();
            if (existing.isEmpty()) {
                remaining -= Math.min(remaining, Math.min(targetSlot.getMaxStackSize(), stack.getMaxStackSize()));
            } else if (ItemStack.isSameItemSameComponents(existing, stack)) {
                int maxStack = Math.min(targetSlot.getMaxStackSize(), existing.getMaxStackSize());
                int space = maxStack - existing.getCount();
                if (space > 0) {
                    remaining -= Math.min(remaining, space);
                }
            }
        }
        return remaining <= 0;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.clearContainer(player, this.prizeInputContainer);
        this.container.stopOpen(player);
    }

    public boolean isBlocked() {
        ItemStack ticketStack = container.getItem(0);
        if (ticketStack.isEmpty()) {
            return false;
        }

        if (ticketStack.is(ModItems.TICKET_BAG.get()) && !TicketBagItem.hasRedeemableLootTickets(ticketStack)) {
            return false;
        }

        // Check if output slots have items (normal blocked state)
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
