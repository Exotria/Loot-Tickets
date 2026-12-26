package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.component.LootTicketData;
import com.leclowndu93150.loottickets.item.LootTicketItem;
import com.leclowndu93150.loottickets.item.TicketBagItem;
import com.leclowndu93150.loottickets.registry.ModBlockEntities;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import com.leclowndu93150.loottickets.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class RedemptionCenterBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer {

    private static final int TICKET_SLOT = 0;
    private static final int OUTPUT_SLOT_START = 1;
    private static final int OUTPUT_SLOT_COUNT = 27;
    private static final int CONTAINER_SIZE = 1 + OUTPUT_SLOT_COUNT;

    private static final int[] SLOTS_FOR_DOWN;

    static {
        SLOTS_FOR_DOWN = new int[OUTPUT_SLOT_COUNT];
        for (int i = 0; i < OUTPUT_SLOT_COUNT; i++) {
            SLOTS_FOR_DOWN[i] = OUTPUT_SLOT_START + i;
        }
    }

    private NonNullList<ItemStack> items = NonNullList.withSize(CONTAINER_SIZE, ItemStack.EMPTY);
    private int bagRedeemMask = TicketBagItem.Category.defaultRedeemMask();

    public RedemptionCenterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.REDEMPTION_CENTER.get(), pos, state);
    }

    public int getBagRedeemMask() {
        return this.bagRedeemMask;
    }

    public void setBagRedeemMask(int mask) {
        int sanitized = mask & TicketBagItem.Category.defaultRedeemMask();
        if (this.bagRedeemMask != sanitized) {
            this.bagRedeemMask = sanitized;
            setChanged();
        }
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
        setBagRedeemMask(this.bagRedeemMask ^ category.bitMask());
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RedemptionCenterBlockEntity blockEntity) {
        blockEntity.tick(level, pos);
    }

    private void tick(Level level, BlockPos pos) {
        if (hasOutputItems()) {
            return;
        }

        ItemStack slotStack = items.get(TICKET_SLOT);
        if (slotStack.isEmpty()) {
            return;
        }

        // Handle ticket bag
        if (slotStack.is(ModItems.TICKET_BAG.get())) {
            processTicketFromBag(slotStack, level, pos);
            return;
        }

        // Handle regular ticket
        if (!LootTicketItem.isAnyLootTicket(slotStack)) {
            return;
        }

        LootTicketData data = slotStack.get(ModDataComponents.LOOT_TICKET_DATA.get());
        if (data == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }

        // Skip blacklisted loot tables
        if (!Config.isLootTableRedeemable(data.lootTable().location())) {
            return;
        }

        LootTable lootTable = serverLevel.getServer()
            .reloadableRegistries()
            .getLootTable(data.lootTable());

        if (lootTable == LootTable.EMPTY) {
            return;
        }

        LootParams params = buildLootParams(serverLevel, data.lootTable(), lootTable);
        com.leclowndu93150.loottickets.util.LazyMapContext.enter();
        try {
            lootTable.getRandomItems(params).forEach(this::addLootToOutput);
        } finally {
            com.leclowndu93150.loottickets.util.LazyMapContext.exit();
        }

        slotStack.shrink(1);
        setChanged();

        level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    private void processTicketFromBag(ItemStack bagStack, Level level, BlockPos pos) {
        int slotIdx = TicketBagItem.findFirstRedeemableLootTicketSlot(bagStack, this.bagRedeemMask);
        if (slotIdx < 0) {
            return;
        }

        ItemStack ticketStack = TicketBagItem.getTicketInSlot(bagStack, slotIdx);
        if (ticketStack.isEmpty()) {
            return;
        }

        LootTicketData data = ticketStack.get(ModDataComponents.LOOT_TICKET_DATA.get());
        if (data == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }

        // Skip blacklisted loot tables
        if (!Config.isLootTableRedeemable(data.lootTable().location())) {
            return;
        }

        LootTable lootTable = serverLevel.getServer()
            .reloadableRegistries()
            .getLootTable(data.lootTable());

        if (lootTable == LootTable.EMPTY) {
            return;
        }

        LootParams params = buildLootParams(serverLevel, data.lootTable(), lootTable);
        com.leclowndu93150.loottickets.util.LazyMapContext.enter();
        try {
            lootTable.getRandomItems(params).forEach(this::addLootToOutput);
        } finally {
            com.leclowndu93150.loottickets.util.LazyMapContext.exit();
        }

        TicketBagItem.removeOneFromSlot(bagStack, slotIdx);
        setChanged();

        level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    private LootParams buildLootParams(
        ServerLevel serverLevel,
        net.minecraft.resources.ResourceKey<LootTable> lootTableKey,
        LootTable lootTable
    ) {
        Vec3 origin = Vec3.atCenterOf(worldPosition);
        if (lootTable.getParamSet() == LootContextParamSets.ENTITY
            || lootTableKey.location().getPath().startsWith("entities/")) {
            net.neoforged.neoforge.common.util.FakePlayer fakePlayer =
                net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(serverLevel);
            net.minecraft.world.entity.Entity targetEntity = createDummyEntityForLootTable(serverLevel, lootTableKey, fakePlayer);
            return new LootParams.Builder(serverLevel)
                .withParameter(LootContextParams.ORIGIN, origin)
                .withParameter(LootContextParams.THIS_ENTITY, targetEntity)
                .withParameter(LootContextParams.DAMAGE_SOURCE, serverLevel.damageSources().playerAttack(fakePlayer))
                .withOptionalParameter(LootContextParams.ATTACKING_ENTITY, fakePlayer)
                .withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, fakePlayer)
                .withOptionalParameter(LootContextParams.LAST_DAMAGE_PLAYER, fakePlayer)
                .create(LootContextParamSets.ENTITY);
        }

        return new LootParams.Builder(serverLevel)
            .withParameter(LootContextParams.ORIGIN, origin)
            .create(LootContextParamSets.CHEST);
    }

    private static net.minecraft.world.entity.Entity createDummyEntityForLootTable(
        ServerLevel serverLevel,
        net.minecraft.resources.ResourceKey<LootTable> lootTableKey,
        net.minecraft.world.entity.Entity fallback
    ) {
        String path = lootTableKey.location().getPath();
        if (!path.startsWith("entities/")) {
            return fallback;
        }
        String entityPath = path.substring("entities/".length());
        int slash = entityPath.indexOf('/');
        if (slash > 0) {
            entityPath = entityPath.substring(0, slash);
        }
        net.minecraft.resources.ResourceLocation entityId =
            net.minecraft.resources.ResourceLocation.tryBuild(lootTableKey.location().getNamespace(), entityPath);
        if (entityId == null) {
            return fallback;
        }
        try {
            var typeOpt = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(entityId);
            if (typeOpt.isPresent()) {
                net.minecraft.world.entity.Entity created = typeOpt.get().create(serverLevel);
                if (created != null) {
                    return created;
                }
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    private boolean hasOutputItems() {
        for (int i = OUTPUT_SLOT_START; i < CONTAINER_SIZE; i++) {
            if (!items.get(i).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private void addLootToOutput(ItemStack loot) {
        for (int i = OUTPUT_SLOT_START; i < CONTAINER_SIZE && !loot.isEmpty(); i++) {
            ItemStack existing = items.get(i);
            if (existing.isEmpty()) {
                items.set(i, loot.copy());
                return;
            } else if (ItemStack.isSameItemSameComponents(existing, loot)) {
                int canAdd = existing.getMaxStackSize() - existing.getCount();
                int toAdd = Math.min(canAdd, loot.getCount());
                existing.grow(toAdd);
                loot.shrink(toAdd);
            }
        }

        if (!loot.isEmpty() && level != null) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, loot);
        }
    }

    private static final int[] SLOTS_FOR_UP = new int[]{TICKET_SLOT};

    @Override
    public int[] getSlotsForFace(Direction side) {
        // Top: ticket slot for input only
        // Bottom: output slots for extraction only
        // Sides: nothing
        if (side == Direction.UP) {
            return SLOTS_FOR_UP;
        } else if (side == Direction.DOWN) {
            return SLOTS_FOR_DOWN;
        }
        return new int[0];
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction direction) {
        // Allow hopper input to ticket slot from above only
        if (slot == TICKET_SLOT && direction == Direction.UP) {
            if (LootTicketItem.isAnyLootTicket(stack) && stack.has(ModDataComponents.LOOT_TICKET_DATA.get())) {
                return !hasOutputItems();
            }
            if (stack.is(ModItems.TICKET_BAG.get()) && TicketBagItem.hasRedeemableLootTickets(stack, this.bagRedeemMask)) {
                return !hasOutputItems();
            }
        }
        return false;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction direction) {
        // NEVER allow extraction from ticket slot via hoppers
        if (slot == TICKET_SLOT) {
            return false;
        }
        // Only allow extraction from output slots via bottom
        return slot >= OUTPUT_SLOT_START && direction == Direction.DOWN;
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("container.loottickets.redemption_center");
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    public int getContainerSize() {
        return CONTAINER_SIZE;
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return new RedemptionCenterMenu(containerId, inventory, this);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == TICKET_SLOT) {
            if (LootTicketItem.isAnyLootTicket(stack) && stack.has(ModDataComponents.LOOT_TICKET_DATA.get())) {
                return true;
            }
            if (stack.is(ModItems.TICKET_BAG.get()) && TicketBagItem.hasRedeemableLootTickets(stack)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
        if (tag.contains("BagRedeemMask")) {
            this.bagRedeemMask = tag.getInt("BagRedeemMask") & TicketBagItem.Category.defaultRedeemMask();
        } else {
            this.bagRedeemMask = TicketBagItem.Category.defaultRedeemMask();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putInt("BagRedeemMask", this.bagRedeemMask);
    }
}
