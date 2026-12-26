package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.catalog.CatalogKey;
import com.leclowndu93150.loottickets.registry.ModBlockEntities;
import com.leclowndu93150.loottickets.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/**
 * BlockEntity for the Ticket Printer machine.
 * Top/side hoppers feed Glimmering Gelatin into slot 0; bottom hoppers extract printed tickets from slot 1.
 */
public class TicketPrinterBlockEntity extends BlockEntity implements WorldlyContainer, MenuProvider {

    public static final int INPUT_SLOT = 0;
    public static final int OUTPUT_SLOT = 1;
    private static final int[] TOP_AND_SIDE_SLOTS = new int[]{INPUT_SLOT};
    private static final int[] BOTTOM_SLOTS = new int[]{OUTPUT_SLOT};

    private final NonNullList<ItemStack> items = NonNullList.withSize(2, ItemStack.EMPTY);
    @Nullable
    private CatalogKey selectedBlueprint = null;
    private int printProgress = 0;

    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> printProgress;
                case 1 -> Math.max(1, Config.printerPrintTicks);
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            if (index == 0) {
                printProgress = Math.max(0, value);
            }
        }

        @Override
        public int getCount() {
            return 2;
        }
    };

    public TicketPrinterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TICKET_PRINTER.get(), pos, state);
    }

    public ContainerData getDataAccess() {
        return dataAccess;
    }

    @Nullable
    public CatalogKey getSelectedBlueprint() {
        return selectedBlueprint;
    }

    public void setSelectedBlueprint(@Nullable CatalogKey key) {
        if ((selectedBlueprint == null && key == null) || (selectedBlueprint != null && selectedBlueprint.equals(key))) {
            return;
        }
        this.selectedBlueprint = key;
        this.printProgress = 0;
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, TicketPrinterBlockEntity printer) {
        if (level.isClientSide) {
            return;
        }
        boolean active = printer.canPrintNow();
        if (active) {
            int duration = Math.max(1, Config.printerPrintTicks);
            printer.printProgress++;
            if (printer.printProgress >= duration) {
                printer.completePrint(level, pos);
            }
            printer.setChanged();
        } else if (printer.printProgress != 0) {
            printer.printProgress = 0;
            printer.setChanged();
        }

        if (state.getValue(TicketPrinterBlock.PRINTING) != active) {
            level.setBlock(pos, state.setValue(TicketPrinterBlock.PRINTING, active), Block.UPDATE_ALL);
        }
    }

    private boolean canPrintNow() {
        if (selectedBlueprint == null || !selectedBlueprint.isDuplicatable()) {
            return false;
        }
        int cost = Math.max(1, Config.printerGelatinCost);
        ItemStack input = items.get(INPUT_SLOT);
        if (input.isEmpty() || !input.is(ModItems.GLIMMERING_GELATIN.get()) || input.getCount() < cost) {
            return false;
        }
        ItemStack targetOutput = selectedBlueprint.createTicketStack(1);
        ItemStack currentOut = items.get(OUTPUT_SLOT);
        if (currentOut.isEmpty()) {
            return true;
        }
        return ItemStack.isSameItemSameComponents(currentOut, targetOutput)
            && currentOut.getCount() + targetOutput.getCount() <= currentOut.getMaxStackSize();
    }

    private void completePrint(Level level, BlockPos pos) {
        if (selectedBlueprint == null) {
            return;
        }
        int cost = Math.max(1, Config.printerGelatinCost);
        items.get(INPUT_SLOT).shrink(cost);
        ItemStack printed = selectedBlueprint.createTicketStack(1);
        ItemStack currentOut = items.get(OUTPUT_SLOT);
        if (currentOut.isEmpty()) {
            items.set(OUTPUT_SLOT, printed);
        } else {
            currentOut.grow(1);
        }
        printProgress = 0;
        setChanged();

        level.playSound(
            null, pos,
            SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS,
            0.55F, 1.15F + level.random.nextFloat() * 0.15F
        );
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                ParticleTypes.ENCHANT,
                pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5,
                6, 0.2, 0.1, 0.2, 0.15
            );
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putInt("PrintProgress", printProgress);
        if (selectedBlueprint != null) {
            tag.putString("SelectedBlueprint", selectedBlueprint.encode());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.clear();
        ContainerHelper.loadAllItems(tag, items, registries);
        printProgress = Math.max(0, tag.getInt("PrintProgress"));
        selectedBlueprint = tag.contains("SelectedBlueprint")
            ? CatalogKey.parse(tag.getString("SelectedBlueprint"))
            : null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        if (selectedBlueprint != null) {
            tag.putString("SelectedBlueprint", selectedBlueprint.encode());
        }
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        selectedBlueprint = tag.contains("SelectedBlueprint")
            ? CatalogKey.parse(tag.getString("SelectedBlueprint"))
            : null;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.loottickets.ticket_printer");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new TicketPrinterMenu(containerId, playerInventory, this, this.dataAccess);
    }

    // --- WorldlyContainer ---

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? BOTTOM_SLOTS : TOP_AND_SIDE_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction) {
        return index == INPUT_SLOT
            && direction != Direction.DOWN
            && stack.is(ModItems.GLIMMERING_GELATIN.get());
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        return index == OUTPUT_SLOT && direction == Direction.DOWN;
    }

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack s : items) {
            if (!s.isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack res = ContainerHelper.removeItem(items, slot, amount);
        if (!res.isEmpty()) {
            setChanged();
        }
        return res;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        if (stack.getCount() > getMaxStackSize()) {
            stack.setCount(getMaxStackSize());
        }
        setChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == INPUT_SLOT && stack.is(ModItems.GLIMMERING_GELATIN.get());
    }

    @Override
    public boolean stillValid(Player player) {
        return level != null && level.getBlockEntity(worldPosition) == this
            && player.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) <= 64.0;
    }

    @Override
    public void clearContent() {
        items.clear();
        setChanged();
    }
}
