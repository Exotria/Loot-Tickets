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

    public RedemptionCenterTicketSlot(Container container, int slot, int x, int y) {
        this(container, slot, x, y, () -> true);
    }

    public RedemptionCenterTicketSlot(Container container, int slot, int x, int y, BooleanSupplier activeSupplier) {
        super(container, slot, x, y);
        this.activeSupplier = activeSupplier;
    }

    @Override
    public boolean isActive() {
        return activeSupplier.getAsBoolean();
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        if (stack.is(ModItems.LOOT_TICKET.get()) && stack.has(ModDataComponents.LOOT_TICKET_DATA.get())) {
            return true;
        }
        if (stack.is(ModItems.TICKET_BAG.get()) && TicketBagItem.getTicketCount(stack) > 0) {
            return true;
        }
        return false;
    }
}
