package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.item.TicketBagItem;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import com.leclowndu93150.loottickets.registry.ModItems;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.function.BooleanSupplier;

public class RedemptionCenterTicketSlot extends Slot {

    private final BooleanSupplier activeSupplier;
    private final boolean allowSpawnerTickets;

    public RedemptionCenterTicketSlot(Container container, int slot, int x, int y) {
        this(container, slot, x, y, () -> true, false);
    }

    public RedemptionCenterTicketSlot(Container container, int slot, int x, int y, BooleanSupplier activeSupplier) {
        this(container, slot, x, y, activeSupplier, false);
    }

    public RedemptionCenterTicketSlot(Container container, int slot, int x, int y, BooleanSupplier activeSupplier, boolean allowSpawnerTickets) {
        super(container, slot, x, y);
        this.activeSupplier = activeSupplier;
        this.allowSpawnerTickets = allowSpawnerTickets;
    }

    @Override
    public boolean isActive() {
        return activeSupplier.getAsBoolean();
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        if (com.leclowndu93150.loottickets.item.LootTicketItem.isAnyLootTicket(stack) && stack.has(ModDataComponents.LOOT_TICKET_DATA.get())) {
            return true;
        }
        if (allowSpawnerTickets) {
            if (stack.is(ModItems.SPAWNER_TICKET.get()) && stack.has(ModDataComponents.SPAWNER_TICKET_DATA.get())) {
                return true;
            }
            if (stack.is(ModItems.TICKET_BAG.get()) && TicketBagItem.getTicketCount(stack) > 0) {
                return true;
            }
            return false;
        }
        if (stack.is(ModItems.TICKET_BAG.get()) && TicketBagItem.hasRedeemableLootTickets(stack)) {
            return true;
        }
        return false;
    }
}
