package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.catalog.CatalogKey;
import com.leclowndu93150.loottickets.catalog.PlayerCatalogData;
import com.leclowndu93150.loottickets.registry.ModAttachments;
import com.leclowndu93150.loottickets.registry.ModItems;
import com.leclowndu93150.loottickets.registry.ModMenuTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.Optional;

public class TicketPrinterMenu extends AbstractContainerMenu {

    public static final int INPUT_SLOT_X = 42;
    public static final int INPUT_SLOT_Y = 36;
    public static final int OUTPUT_SLOT_X = 122;
    public static final int OUTPUT_SLOT_Y = 36;

    @Nullable
    private final TicketPrinterBlockEntity blockEntity;
    private final Container container;
    private final ContainerData data;

    public TicketPrinterMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, null, new SimpleContainerData(2));
    }

    public TicketPrinterMenu(
        int containerId,
        Inventory playerInventory,
        @Nullable TicketPrinterBlockEntity blockEntity,
        ContainerData data
    ) {
        super(ModMenuTypes.TICKET_PRINTER_MENU.get(), containerId);
        this.blockEntity = blockEntity;
        this.container = blockEntity != null ? blockEntity : new SimpleContainer(2);
        this.data = data;

        // Slot 0: Glimmering Gelatin input
        this.addSlot(new Slot(container, TicketPrinterBlockEntity.INPUT_SLOT, INPUT_SLOT_X, INPUT_SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(ModItems.GLIMMERING_GELATIN.get());
            }
        });

        // Slot 1: Printed Ticket output
        this.addSlot(new Slot(container, TicketPrinterBlockEntity.OUTPUT_SLOT, OUTPUT_SLOT_X, OUTPUT_SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });

        // Player inventory (3x9)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }

        // Player hotbar
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }

        this.addDataSlots(data);
    }

    @Nullable
    public CatalogKey getSelectedBlueprint() {
        return blockEntity != null ? blockEntity.getSelectedBlueprint() : null;
    }

    public int getPrintProgress() {
        return data.get(0);
    }

    public int getPrintDuration() {
        return Math.max(1, data.get(1));
    }

    public ItemStack getInputStack() {
        return container.getItem(TicketPrinterBlockEntity.INPUT_SLOT);
    }

    public void handleSelectBlueprint(ServerPlayer player, Optional<CatalogKey> target) {
        if (blockEntity == null) {
            return;
        }
        if (target.isEmpty()) {
            blockEntity.setSelectedBlueprint(null);
            return;
        }
        CatalogKey key = target.get();
        if (!key.isDuplicatable()) {
            player.displayClientMessage(
                Component.translatable("gui.loottickets.printer.blacklisted").withStyle(ChatFormatting.RED),
                true
            );
            return;
        }
        PlayerCatalogData catalogData = player.getData(ModAttachments.PLAYER_CATALOG);
        if (!catalogData.hasBlueprintUnlocked(key)) {
            player.displayClientMessage(
                Component.translatable("message.loottickets.printer.not_unlocked").withStyle(ChatFormatting.YELLOW),
                true
            );
            return;
        }
        blockEntity.setSelectedBlueprint(key);
        player.level().playSound(
            null, blockEntity.getBlockPos(),
            SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS,
            0.55F, 1.3F
        );
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        if (index == 0 || index == 1) {
            if (!this.moveItemStackTo(stack, 2, 38, true)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.is(ModItems.GLIMMERING_GELATIN.get())) {
            if (!this.moveItemStackTo(stack, 0, 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (index < 29) {
            if (!this.moveItemStackTo(stack, 29, 38, false)) {
                return ItemStack.EMPTY;
            }
        } else if (!this.moveItemStackTo(stack, 2, 29, false)) {
            return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }
}
