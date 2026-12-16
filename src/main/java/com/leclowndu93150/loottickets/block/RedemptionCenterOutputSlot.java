package com.leclowndu93150.loottickets.block;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.function.BooleanSupplier;

public class RedemptionCenterOutputSlot extends Slot {

    private final BooleanSupplier activeSupplier;

    public RedemptionCenterOutputSlot(Container container, int slot, int x, int y) {
        this(container, slot, x, y, () -> true);
    }

    public RedemptionCenterOutputSlot(Container container, int slot, int x, int y, BooleanSupplier activeSupplier) {
        super(container, slot, x, y);
        this.activeSupplier = activeSupplier;
    }

    @Override
    public boolean isActive() {
        return activeSupplier.getAsBoolean();
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return false;
    }
}
