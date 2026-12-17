package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.registry.ModBlockEntities;
import com.leclowndu93150.loottickets.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

import javax.annotation.Nullable;

/**
 * Tracks exact melted enchantment levels (out of 30 per batch) and exposes composter-style
 * top-in / bottom-out hopper automation for the Enchantment Crucible.
 */
public class EnchantmentCrucibleBlockEntity extends BlockEntity implements WorldlyContainer {

    public static final int LEVELS_PER_BATCH = 30;
    public static final int SIMMER_TICKS = 20;

    private static final int INPUT_SLOT = 0;
    private static final int OUTPUT_SLOT = 1;
    private static final int[] TOP_SLOTS = new int[]{INPUT_SLOT};
    private static final int[] BOTTOM_SLOTS = new int[]{OUTPUT_SLOT};
    private static final int[] NO_SLOTS = new int[0];

    private static final DustParticleOptions GELATIN_DUST =
        new DustParticleOptions(new Vector3f(0.85F, 0.36F, 0.96F), 0.9F);

    private int storedLevels = 0;
    private boolean hasOutput = false;

    public EnchantmentCrucibleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ENCHANTMENT_CRUCIBLE.get(), pos, state);
    }

    /**
     * Sums all enchantment levels present on an item (both regular ENCHANTMENTS on gear
     * and STORED_ENCHANTMENTS on Enchanted Books).
     */
    public static int getTotalEnchantmentLevels(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        int total = 0;

        ItemEnchantments regular = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (it.unimi.dsi.fastutil.objects.Object2IntMap.Entry<Holder<Enchantment>> entry : regular.entrySet()) {
            total += Math.max(0, entry.getIntValue());
        }

        ItemEnchantments stored = stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (it.unimi.dsi.fastutil.objects.Object2IntMap.Entry<Holder<Enchantment>> entry : stored.entrySet()) {
            total += Math.max(0, entry.getIntValue());
        }

        return total;
    }

    public static int getLevelsPerBatch() {
        return Math.max(1, com.leclowndu93150.loottickets.Config.crucibleLevelsPerBatch);
    }

    public int getStoredLevels() {
        return storedLevels;
    }

    public boolean hasOutput() {
        return hasOutput;
    }

    public boolean canAcceptInput() {
        return !hasOutput && storedLevels < getLevelsPerBatch();
    }

    /**
     * Melts an enchanted item into the crucible. Returns the number of enchantment levels added,
     * or 0 if the item had no enchantments or the crucible cannot accept input right now.
     */
    public int addEnchantedItem(ItemStack stack) {
        if (!canAcceptInput()) {
            return 0;
        }
        int levels = getTotalEnchantmentLevels(stack);
        if (levels <= 0) {
            return 0;
        }

        int count = Math.max(1, stack.getCount());
        int added = levels * count;
        storedLevels += added;
        setChanged();
        syncBlockStateAndSchedule();
        playMeltEffects();
        return added;
    }

    /**
     * Called by EnchantmentCrucibleBlock.tick() after the 20-tick magma simmer finishes.
     */
    public void finishSimmer() {
        if (level == null || level.isClientSide) {
            return;
        }
        int batchCost = getLevelsPerBatch();
        if (!hasOutput && storedLevels >= batchCost) {
            storedLevels -= batchCost;
            hasOutput = true;
            setChanged();
            syncBlockStateAndSchedule();

            level.playSound(null, worldPosition, SoundEvents.COMPOSTER_READY, SoundSource.BLOCKS, 1.0F, 1.0F);
            level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.85F, 1.25F);
            if (level instanceof ServerLevel serverLevel) {
                double cx = worldPosition.getX() + 0.5;
                double cy = worldPosition.getY() + 1.05;
                double cz = worldPosition.getZ() + 0.5;
                serverLevel.sendParticles(GELATIN_DUST, cx, cy, cz, 14, 0.25, 0.15, 0.25, 0.03);
                serverLevel.sendParticles(ParticleTypes.END_ROD, cx, cy, cz, 6, 0.2, 0.15, 0.2, 0.03);
            }
        }
    }

    /**
     * Extracts the ready Glimmering Gelatin (for right-click or bottom hopper).
     */
    public ItemStack extractOutput() {
        if (!hasOutput) {
            return ItemStack.EMPTY;
        }
        hasOutput = false;
        setChanged();
        syncBlockStateAndSchedule();
        return new ItemStack(ModItems.GLIMMERING_GELATIN.get());
    }

    public int computeVisualLevel() {
        int batchCost = getLevelsPerBatch();
        if (hasOutput) {
            return EnchantmentCrucibleBlock.READY_LEVEL;
        }
        if (storedLevels >= batchCost) {
            return EnchantmentCrucibleBlock.FULL_LEVEL;
        }
        if (storedLevels <= 0) {
            return 0;
        }
        // Map 1..(batchCost-1) smoothly across visual levels 1..6
        return Math.min(6, 1 + ((storedLevels * 6) - 1) / batchCost);
    }

    private void syncBlockStateAndSchedule() {
        if (level == null || level.isClientSide) {
            return;
        }
        BlockState current = getBlockState();
        if (!(current.getBlock() instanceof EnchantmentCrucibleBlock)) {
            return;
        }
        int targetLevel = computeVisualLevel();
        if (current.getValue(EnchantmentCrucibleBlock.LEVEL) != targetLevel) {
            level.setBlock(worldPosition, current.setValue(EnchantmentCrucibleBlock.LEVEL, targetLevel), Block.UPDATE_ALL);
        }
        if (!hasOutput && storedLevels >= getLevelsPerBatch()) {
            level.scheduleTick(worldPosition, current.getBlock(), SIMMER_TICKS);
        }
    }

    private void playMeltEffects() {
        if (level == null || level.isClientSide) {
            return;
        }
        float pitch = 0.85F + Math.min(1.0F, (float) storedLevels / getLevelsPerBatch()) * 0.45F;
        level.playSound(null, worldPosition, SoundEvents.COMPOSTER_FILL_SUCCESS, SoundSource.BLOCKS, 0.9F, pitch);
        level.playSound(null, worldPosition, SoundEvents.MAGMA_CUBE_SQUISH, SoundSource.BLOCKS, 0.55F, 1.1F + level.random.nextFloat() * 0.2F);

        if (level instanceof ServerLevel serverLevel) {
            double cx = worldPosition.getX() + 0.5;
            double cy = worldPosition.getY() + 0.85;
            double cz = worldPosition.getZ() + 0.5;
            serverLevel.sendParticles(GELATIN_DUST, cx, cy, cz, 8, 0.22, 0.12, 0.22, 0.02);
            serverLevel.sendParticles(ParticleTypes.FLAME, cx, cy - 0.1, cz, 4, 0.18, 0.08, 0.18, 0.01);
            serverLevel.sendParticles(ParticleTypes.ENCHANT, cx, cy + 0.35, cz, 10, 0.25, 0.2, 0.25, 0.25);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide && !hasOutput && storedLevels >= getLevelsPerBatch()) {
            level.scheduleTick(worldPosition, getBlockState().getBlock(), SIMMER_TICKS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("StoredLevels", storedLevels);
        tag.putBoolean("HasOutput", hasOutput);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        storedLevels = Math.max(0, tag.getInt("StoredLevels"));
        hasOutput = tag.getBoolean("HasOutput");
    }

    // --- WorldlyContainer (Composter-style top input, bottom output) ---

    @Override
    public int[] getSlotsForFace(Direction side) {
        if (side == Direction.UP) {
            return TOP_SLOTS;
        }
        if (side == Direction.DOWN) {
            return BOTTOM_SLOTS;
        }
        return NO_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction) {
        return index == INPUT_SLOT
            && direction == Direction.UP
            && canAcceptInput()
            && getTotalEnchantmentLevels(stack) > 0;
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        return index == OUTPUT_SLOT
            && direction == Direction.DOWN
            && hasOutput
            && stack.is(ModItems.GLIMMERING_GELATIN.get());
    }

    @Override
    public int getContainerSize() {
        return 2;
    }

    @Override
    public boolean isEmpty() {
        return !hasOutput;
    }

    @Override
    public ItemStack getItem(int slot) {
        if (slot == OUTPUT_SLOT && hasOutput) {
            return new ItemStack(ModItems.GLIMMERING_GELATIN.get());
        }
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (slot == OUTPUT_SLOT && hasOutput && amount > 0) {
            return extractOutput();
        }
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (slot == OUTPUT_SLOT && hasOutput) {
            return extractOutput();
        }
        return ItemStack.EMPTY;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot == INPUT_SLOT) {
            if (!stack.isEmpty() && level != null && !level.isClientSide) {
                addEnchantedItem(stack);
            }
        } else if (slot == OUTPUT_SLOT) {
            if (stack.isEmpty() && hasOutput) {
                extractOutput();
            }
        }
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == INPUT_SLOT && canAcceptInput() && getTotalEnchantmentLevels(stack) > 0;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void clearContent() {
        storedLevels = 0;
        hasOutput = false;
        setChanged();
        syncBlockStateAndSchedule();
    }
}
