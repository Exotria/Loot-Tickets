package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.network.ClientPrizeTradeCache;
import com.leclowndu93150.loottickets.prize.PrizeTrade;
import com.leclowndu93150.loottickets.registry.ModBlocks;
import com.leclowndu93150.loottickets.registry.ModMenuTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Multi-slot Prize Counter menu supporting up to 9 arbitrary input slots (tickets, bags,
 * catalysts, Chilled Sunglasses, etc.) so fresh players can combine mixed loose tickets
 * for wildcard trades and elaborate modular upgrades.
 */
public class PrizeCounterMenu extends AbstractContainerMenu {

    public static final int PRIZE_INPUT_COUNT = 9;
    public static final int[] INPUT_SLOT_X = new int[]{14, 32, 50, 14, 32, 50, 14, 32, 50};
    public static final int[] INPUT_SLOT_Y = new int[]{18, 18, 18, 36, 36, 36, 54, 54, 54};
    public static final int PRIZE_OUTPUT_SLOT_X = 126;
    public static final int PRIZE_OUTPUT_SLOT_Y = 36;

    public static final int PRIZE_INPUT_START = 0;
    public static final int PRIZE_INPUT_END = PRIZE_INPUT_COUNT;
    public static final int PRIZE_OUTPUT_SLOT_INDEX = PRIZE_INPUT_COUNT;
    private static final int PLAYER_INV_START = PRIZE_OUTPUT_SLOT_INDEX + 1;
    private static final int PLAYER_INV_END = PLAYER_INV_START + 36;

    private final ContainerLevelAccess access;
    private final Level level;
    private final DataSlot selectedTradeData = DataSlot.standalone();
    private boolean suppressAutoReselect = false;
    private long lastSoundTime = 0L;

    private final Container prizeInputContainer = new SimpleContainer(PRIZE_INPUT_COUNT) {
        @Override
        public void setChanged() {
            super.setChanged();
            if (!PrizeCounterMenu.this.suppressAutoReselect) {
                PrizeCounterMenu.this.slotsChanged(this);
            }
        }
    };
    private final ResultContainer prizeResultContainer = new ResultContainer();

    public PrizeCounterMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, ContainerLevelAccess.NULL);
    }

    public PrizeCounterMenu(int containerId, Inventory playerInventory, ContainerLevelAccess access) {
        super(ModMenuTypes.PRIZE_COUNTER_MENU.get(), containerId);
        this.access = access;
        this.level = playerInventory.player.level();

        this.selectedTradeData.set(-1);
        this.addDataSlot(this.selectedTradeData);

        // Slots 0..8: 3x3 unrestricted input slots
        for (int i = 0; i < PRIZE_INPUT_COUNT; i++) {
            this.addSlot(new Slot(this.prizeInputContainer, i, INPUT_SLOT_X[i], INPUT_SLOT_Y[i]));
        }

        // Slot 4: Prize output slot
        this.addSlot(new Slot(this.prizeResultContainer, 0, PRIZE_OUTPUT_SLOT_X, PRIZE_OUTPUT_SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) {
                PrizeTrade trade = PrizeCounterMenu.this.getSelectedPrizeTrade();
                return trade != null && trade.canAfford(PrizeCounterMenu.this.getPrizeInputStacks());
            }

            @Override
            public void onTake(Player player, ItemStack stack) {
                stack.onCraftedBy(player.level(), player, stack.getCount());
                PrizeTrade consumedTrade = PrizeCounterMenu.this.getSelectedPrizeTrade();
                List<ItemStack> inputs = PrizeCounterMenu.this.getPrizeInputStacks();

                if (consumedTrade != null && consumedTrade.consumeTickets(inputs)) {
                    PrizeCounterMenu.this.suppressAutoReselect = true;
                    try {
                        for (int i = 0; i < inputs.size(); i++) {
                            if (inputs.get(i).isEmpty()) {
                                PrizeCounterMenu.this.prizeInputContainer.setItem(i, ItemStack.EMPTY);
                            }
                        }
                        PrizeCounterMenu.this.prizeInputContainer.setChanged();
                    } finally {
                        PrizeCounterMenu.this.suppressAutoReselect = false;
                    }

                    // Keep tracking the exact same trade if still affordable (never spill shift-click onto another mob spawner)
                    List<PrizeTrade> updatedTrades = PrizeCounterMenu.this.getAllPrizeTrades();
                    int newIndex = updatedTrades.indexOf(consumedTrade);
                    if (newIndex >= 0 && updatedTrades.get(newIndex).canAfford(PrizeCounterMenu.this.getPrizeInputStacks())) {
                        PrizeCounterMenu.this.selectedTradeData.set(newIndex);
                    } else {
                        PrizeCounterMenu.this.selectedTradeData.set(-1);
                    }
                    PrizeCounterMenu.this.updatePrizeResultSlot();

                    if (!player.level().isClientSide) {
                        long now = player.level().getGameTime();
                        if (PrizeCounterMenu.this.lastSoundTime != now) {
                            player.level().playSound(
                                null, player.blockPosition(),
                                SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS,
                                0.8F, 1.15F
                            );
                            PrizeCounterMenu.this.lastSoundTime = now;
                        }
                    }
                } else {
                    PrizeCounterMenu.this.updatePrizeResultSlot();
                }

                super.onTake(player, stack);
            }
        });

        // Slots 10..36: Player main inventory
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 102 + row * 18));
            }
        }

        // Slots 37..45: Player hotbar
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 160));
        }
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

    public boolean isPrizeTradesEnabled() {
        return level.isClientSide ? ClientPrizeTradeCache.isEnabled() : Config.enablePrizeTrades;
    }

    public boolean isSpawnerCraftingEnabled() {
        return level.isClientSide ? ClientPrizeTradeCache.isSpawnerCraftingEnabled() : Config.enableSpawnerCrafting;
    }

    public int getSpawnerTradeCost() {
        return Math.max(1, level.isClientSide ? ClientPrizeTradeCache.getSpawnerTradeCost() : Config.spawnerTradeCost);
    }

    public boolean isMobToSpawnerEnabled() {
        return level.isClientSide ? ClientPrizeTradeCache.isMobToSpawnerEnabled() : Config.enableMobTicketSpawnerCrafting;
    }

    public int getMobToSpawnerCost() {
        return Math.max(1, level.isClientSide ? ClientPrizeTradeCache.getMobToSpawnerCost() : Config.mobTicketSpawnerCost);
    }

    public boolean isStructureBlockRedemptionEnabled() {
        return level.isClientSide ? ClientPrizeTradeCache.isStructureBlockRedemptionEnabled() : Config.enableStructureBlockRedemption;
    }

    public List<PrizeTrade> getAllPrizeTrades() {
        if (!isPrizeTradesEnabled()) {
            return List.of();
        }
        List<PrizeTrade> staticTrades = level.isClientSide ? ClientPrizeTradeCache.getPrizeTrades() : Config.prizeTrades;
        List<PrizeTrade> combined = new ArrayList<>();
        for (PrizeTrade trade : staticTrades) {
            if (trade.hasAllRequiredItemsPresent()) {
                combined.add(trade);
            }
        }

        List<ItemStack> inputs = getPrizeInputStacks();

        if (isSpawnerCraftingEnabled()) {
            int cost = getSpawnerTradeCost();
            Map<ResourceLocation, Integer> spawnerCounts = PrizeTrade.extractTicketCounts(inputs, PrizeTrade.TicketKind.SPAWNER);

            if (spawnerCounts.isEmpty()) {
                combined.add(PrizeTrade.createSpawnerPreviewTrade(cost));
            } else {
                List<ResourceLocation> sortedEntityIds = new ArrayList<>(spawnerCounts.keySet());
                sortedEntityIds.sort(Comparator.comparing(ResourceLocation::toString));
                for (ResourceLocation entityId : sortedEntityIds) {
                    if (BuiltInRegistries.ENTITY_TYPE.containsKey(entityId)) {
                        combined.add(PrizeTrade.createDynamicSpawnerTrade(entityId, cost));
                    }
                }
            }
        }

        Map<ResourceLocation, Integer> lootCounts = PrizeTrade.extractTicketCounts(inputs, PrizeTrade.TicketKind.LOOT);

        if (isMobToSpawnerEnabled()) {
            int mobCost = getMobToSpawnerCost();
            List<ResourceLocation> mobTables = new ArrayList<>();
            for (ResourceLocation lootId : lootCounts.keySet()) {
                if (lootId.getPath().startsWith("entities/")) {
                    mobTables.add(lootId);
                }
            }
            if (mobTables.isEmpty()) {
                combined.add(PrizeTrade.createMobToSpawnerPreviewTrade(mobCost));
            } else {
                mobTables.sort(Comparator.comparing(ResourceLocation::toString));
                for (ResourceLocation lootId : mobTables) {
                    ResourceLocation entityId = ResourceLocation.fromNamespaceAndPath(
                        lootId.getNamespace(),
                        lootId.getPath().substring("entities/".length())
                    );
                    if (BuiltInRegistries.ENTITY_TYPE.containsKey(entityId) && !Config.isMobSpawnerBlacklisted(entityId)) {
                        combined.add(PrizeTrade.createDynamicMobToSpawnerTicketTrade(lootId, entityId, mobCost));
                    }
                }
            }
        }

        if (isStructureBlockRedemptionEnabled()) {
            List<ResourceLocation> structTables = new ArrayList<>();
            for (ResourceLocation lootId : lootCounts.keySet()) {
                if (lootId.getPath().startsWith("chests/")) {
                    ResourceLocation structId = com.leclowndu93150.loottickets.structure.StructureBlockRegistry
                        .resolveStructureForLootTable(lootId);
                    if (structId != null) {
                        structTables.add(lootId);
                    }
                }
            }
            if (structTables.isEmpty()) {
                combined.add(PrizeTrade.createStructureBlockPreviewTrade());
            } else {
                structTables.sort(Comparator.comparing(ResourceLocation::toString));
                for (ResourceLocation lootId : structTables) {
                    ResourceLocation structId = com.leclowndu93150.loottickets.structure.StructureBlockRegistry
                        .resolveStructureForLootTable(lootId);
                    if (structId != null) {
                        combined.add(PrizeTrade.createDynamicStructureBlockTrade(lootId, structId));
                    }
                }
            }
        }

        return combined;
    }

    public ItemStack getInputStack(int index) {
        if (index < 0 || index >= PRIZE_INPUT_COUNT) {
            return ItemStack.EMPTY;
        }
        return this.prizeInputContainer.getItem(index);
    }

    public List<ItemStack> getPrizeInputStacks() {
        List<ItemStack> stacks = new ArrayList<>(PRIZE_INPUT_COUNT);
        for (int i = 0; i < PRIZE_INPUT_COUNT; i++) {
            stacks.add(this.prizeInputContainer.getItem(i));
        }
        return stacks;
    }

    public boolean hasAnyPrizeInput() {
        for (int i = 0; i < PRIZE_INPUT_COUNT; i++) {
            if (!this.prizeInputContainer.getItem(i).isEmpty()) {
                return true;
            }
        }
        return false;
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
        List<ItemStack> inputs = getPrizeInputStacks();
        List<Integer> eligible = new ArrayList<>();
        if (!hasAnyPrizeInput()) {
            return eligible;
        }
        for (int i = 0; i < trades.size(); i++) {
            PrizeTrade trade = trades.get(i);
            if (trade.canAfford(inputs) && !trade.createOutputStack(level.registryAccess(), inputs).isEmpty()) {
                eligible.add(i);
            }
        }
        return eligible;
    }

    public boolean hasManualBagTrades() {
        if (!hasAnyPrizeInput()) {
            return false;
        }
        List<ItemStack> inputs = getPrizeInputStacks();
        for (PrizeTrade trade : getAllPrizeTrades()) {
            if (trade.needsManualTicketsFromBag(inputs) && !trade.createOutputStack(level.registryAccess(), inputs).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public List<Integer> getVisibleTradeIndices(boolean showAll) {
        List<PrizeTrade> trades = getAllPrizeTrades();
        List<ItemStack> inputs = getPrizeInputStacks();
        boolean anyInput = hasAnyPrizeInput();
        List<Integer> affordable = new ArrayList<>();
        List<Integer> manualFromBag = new ArrayList<>();
        List<Integer> unaffordable = new ArrayList<>();

        for (int i = 0; i < trades.size(); i++) {
            PrizeTrade trade = trades.get(i);
            if (trade.createOutputStack(level.registryAccess(), inputs).isEmpty()) {
                continue;
            }
            if (anyInput && trade.canAfford(inputs)) {
                affordable.add(i);
            } else if (anyInput && trade.needsManualTicketsFromBag(inputs)) {
                manualFromBag.add(i);
            } else if (showAll) {
                unaffordable.add(i);
            }
        }

        affordable.addAll(manualFromBag);
        if (showAll) {
            affordable.addAll(unaffordable);
        }
        return affordable;
    }

    public void onPrizeTradesUpdated() {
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
        List<ItemStack> inputs = getPrizeInputStacks();

        if (!hasAnyPrizeInput()) {
            this.selectedTradeData.set(-1);
            updatePrizeResultSlot();
            return;
        }

        if (current >= trades.size()) {
            current = -1;
            this.selectedTradeData.set(-1);
        }

        boolean currentAffordable = current >= 0
            && trades.get(current).canAfford(inputs)
            && !trades.get(current).createOutputStack(level.registryAccess(), inputs).isEmpty();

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
        List<ItemStack> inputs = getPrizeInputStacks();

        if (trade != null && trade.canAfford(inputs)) {
            ItemStack output = trade.createOutputStack(level.registryAccess(), inputs);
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
        Slot slot = this.slots.get(slotIndex);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack slotItem = slot.getItem();
        ItemStack copy = slotItem.copy();

        if (slotIndex == PRIZE_OUTPUT_SLOT_INDEX) {
            PrizeTrade trade = getSelectedPrizeTrade();
            if (trade == null || !trade.canAfford(getPrizeInputStacks())) {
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
        } else if (slotIndex >= PRIZE_INPUT_START && slotIndex < PRIZE_INPUT_END) {
            if (!this.moveItemStackTo(slotItem, PLAYER_INV_START, PLAYER_INV_END, true)) {
                return ItemStack.EMPTY;
            }
        } else if (slotIndex >= PLAYER_INV_START && slotIndex < PLAYER_INV_END) {
            if (!this.moveItemStackTo(slotItem, PRIZE_INPUT_START, PRIZE_INPUT_END, false)) {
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
        return stillValid(this.access, player, ModBlocks.PRIZE_COUNTER.get());
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.access.execute((lvl, pos) -> this.clearContainer(player, this.prizeInputContainer));
    }
}
