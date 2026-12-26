package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.entity.FriendermanEntity;
import com.leclowndu93150.loottickets.registry.ModMenuTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class FriendermanBoxMenu extends AbstractContainerMenu {

    public static final int BOX_SLOTS = 27;
    private final Container container;
    @Nullable
    private final FriendermanBoxBlockEntity blockEntity;

    public FriendermanBoxMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, new SimpleContainer(BOX_SLOTS), null);
    }

    public FriendermanBoxMenu(int containerId, Inventory playerInventory, FriendermanBoxBlockEntity be) {
        this(containerId, playerInventory, be, be);
    }

    private FriendermanBoxMenu(
        int containerId,
        Inventory playerInventory,
        Container container,
        @Nullable FriendermanBoxBlockEntity be
    ) {
        super(ModMenuTypes.FRIENDERMAN_BOX_MENU.get(), containerId);
        this.container = container;
        this.blockEntity = be;
        container.startOpen(playerInventory.player);

        // 3x9 courier box slots (shifted down slightly to leave room for the Send Home button bar)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(container, col + row * 9, 8 + col * 18, 36 + row * 18));
            }
        }

        // Player inventory
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 102 + row * 18));
            }
        }
        // Hotbar
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 160));
        }
    }

    public Container getContainer() {
        return this.container;
    }

    public boolean triggerSendHome(ServerPlayer player) {
        if (this.blockEntity == null || this.blockEntity.isRemoved() || this.blockEntity.isDispatching()) {
            return false;
        }
        if (!(this.blockEntity.getLevel() instanceof ServerLevel serverLevel)) {
            return false;
        }
        BlockPos boxPos = this.blockEntity.getBlockPos();
        this.blockEntity.setDispatching(true);
        FriendermanEntity.summonForBox(serverLevel, boxPos, player);
        player.closeContainer();
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        if (this.blockEntity != null && this.blockEntity.isDispatching()) {
            return false;
        }
        return this.container.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();
            if (index < BOX_SLOTS) {
                if (!this.moveItemStackTo(stack, BOX_SLOTS, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.moveItemStackTo(stack, 0, BOX_SLOTS, false)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return result;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.container.stopOpen(player);
    }
}
