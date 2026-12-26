package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.Config;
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
import net.minecraft.tags.EnchantmentTags;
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
 * Tracks rarity-weighted Enchantment Essence (for Glimmering Gelatin) and a secondary
 * Curse bar (for Can of Cursed Soda), exposing composter-style top-in / bottom-out hopper
 * automation for the Enchantment Crucible.
 */
public class EnchantmentCrucibleBlockEntity extends BlockEntity implements WorldlyContainer {

    public static final int SIMMER_TICKS = 20;

    private static final int INPUT_SLOT = 0;
    private static final int OUTPUT_SLOT = 1;
    private static final int[] TOP_SLOTS = new int[]{INPUT_SLOT};
    private static final int[] BOTTOM_SLOTS = new int[]{OUTPUT_SLOT};
    private static final int[] NO_SLOTS = new int[0];

    private static final DustParticleOptions GELATIN_DUST =
        new DustParticleOptions(new Vector3f(0.85F, 0.36F, 0.96F), 0.9F);
    private static final DustParticleOptions CURSE_DUST =
        new DustParticleOptions(new Vector3f(0.32F, 0.88F, 0.36F), 0.9F);

    public record MeltValue(int essence, int curses) {
        public static final MeltValue EMPTY = new MeltValue(0, 0);

        public boolean isEmpty() {
            return essence <= 0 && curses <= 0;
        }
    }

    public enum OutputKind {
        NONE,
        GELATIN,
        CURSED_SODA;

        public ItemStack createStack() {
            return switch (this) {
                case GELATIN -> new ItemStack(ModItems.GLIMMERING_GELATIN.get());
                case CURSED_SODA -> new ItemStack(ModItems.CURSED_SODA.get());
                case NONE -> ItemStack.EMPTY;
            };
        }
    }

    private int storedEssence = 0;
    private int storedCurses = 0;
    private OutputKind readyOutput = OutputKind.NONE;

    public EnchantmentCrucibleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ENCHANTMENT_CRUCIBLE.get(), pos, state);
    }

    /**
     * Evaluates an item's Enchantment Essence and Curse value across both regular ENCHANTMENTS
     * on gear and STORED_ENCHANTMENTS on Enchanted Books.
     *
     * <p>Curse enchantments (#minecraft:curse) contribute 0 essence and +level curses.
     * Regular enchantments score by weight tier (common >=8: 5, uncommon >=4: 10, rare >=2: 20,
     * very rare <=1: 35), scaled by (level / maxLevel) and 1.5x for #minecraft:treasure.</p>
     */
    public static MeltValue evaluateItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return MeltValue.EMPTY;
        }
        int essence = 0;
        int curses = 0;

        ItemEnchantments regular = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (it.unimi.dsi.fastutil.objects.Object2IntMap.Entry<Holder<Enchantment>> entry : regular.entrySet()) {
            int level = entry.getIntValue();
            if (level <= 0) continue;
            Holder<Enchantment> holder = entry.getKey();
            if (holder.is(EnchantmentTags.CURSE)) {
                curses += level;
            } else {
                essence += scoreNonCurseEnchantment(holder, level);
            }
        }

        ItemEnchantments stored = stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (it.unimi.dsi.fastutil.objects.Object2IntMap.Entry<Holder<Enchantment>> entry : stored.entrySet()) {
            int level = entry.getIntValue();
            if (level <= 0) continue;
            Holder<Enchantment> holder = entry.getKey();
            if (holder.is(EnchantmentTags.CURSE)) {
                curses += level;
            } else {
                essence += scoreNonCurseEnchantment(holder, level);
            }
        }

        return (essence > 0 || curses > 0) ? new MeltValue(essence, curses) : MeltValue.EMPTY;
    }

    private static int scoreNonCurseEnchantment(Holder<Enchantment> holder, int level) {
        Enchantment ench = holder.value();
        int weight = ench.definition().weight();
        int base;
        if (weight >= 8) {
            base = 5;
        } else if (weight >= 4) {
            base = 10;
        } else if (weight >= 2) {
            base = 20;
        } else {
            base = 35;
        }
        int maxLevel = Math.max(1, ench.getMaxLevel());
        double scaled = base * ((double) level / maxLevel);
        if (holder.is(EnchantmentTags.TREASURE)) {
            scaled *= 1.5;
        }
        return Math.max(1, (int) Math.round(scaled));
    }

    public static int getEssencePerBatch() {
        return Math.max(1, Config.crucibleLevelsPerBatch);
    }

    public static int getCursesPerBatch() {
        return Math.max(1, Config.crucibleCursesPerBatch);
    }

    public int getStoredEssence() {
        return storedEssence;
    }

    public int getStoredCurses() {
        return storedCurses;
    }

    public OutputKind getReadyOutput() {
        return readyOutput;
    }

    public boolean hasOutput() {
        return readyOutput != OutputKind.NONE;
    }

    public boolean isSimmering() {
        return !hasOutput() && (storedEssence >= getEssencePerBatch() || storedCurses >= getCursesPerBatch());
    }

    public OutputKind getPendingSimmerOutput() {
        if (storedEssence >= getEssencePerBatch()) {
            return OutputKind.GELATIN;
        }
        if (storedCurses >= getCursesPerBatch()) {
            return OutputKind.CURSED_SODA;
        }
        return OutputKind.NONE;
    }

    public boolean canAcceptInput() {
        return !hasOutput() && !isSimmering();
    }

    /**
     * Melts an enchanted item into the crucible. Returns the MeltValue added, or MeltValue.EMPTY
     * if the item had no enchantments or the crucible cannot accept input right now.
     */
    public MeltValue addEnchantedItem(ItemStack stack) {
        if (!canAcceptInput()) {
            return MeltValue.EMPTY;
        }
        MeltValue single = evaluateItem(stack);
        if (single.isEmpty()) {
            return MeltValue.EMPTY;
        }

        int count = Math.max(1, stack.getCount());
        int addedEssence = single.essence() * count;
        int addedCurses = single.curses() * count;
        storedEssence += addedEssence;
        storedCurses += addedCurses;
        setChanged();
        syncBlockStateAndSchedule();
        playMeltEffects(addedCurses > 0 && addedEssence == 0);
        return new MeltValue(addedEssence, addedCurses);
    }

    /**
     * Called by EnchantmentCrucibleBlock.tick() after the 20-tick magma simmer finishes.
     * Prioritizes Glimmering Gelatin if both bars happen to be full; once Gelatin is extracted,
     * the secondary Curse batch automatically simmers next.
     */
    public void finishSimmer() {
        if (level == null || level.isClientSide || hasOutput()) {
            return;
        }
        int essenceBatch = getEssencePerBatch();
        int cursesBatch = getCursesPerBatch();

        if (storedEssence >= essenceBatch) {
            storedEssence -= essenceBatch;
            readyOutput = OutputKind.GELATIN;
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
        } else if (storedCurses >= cursesBatch) {
            storedCurses -= cursesBatch;
            readyOutput = OutputKind.CURSED_SODA;
            setChanged();
            syncBlockStateAndSchedule();

            level.playSound(null, worldPosition, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.9F, 1.25F);
            level.playSound(null, worldPosition, SoundEvents.COMPOSTER_READY, SoundSource.BLOCKS, 0.8F, 0.8F);
            if (level instanceof ServerLevel serverLevel) {
                double cx = worldPosition.getX() + 0.5;
                double cy = worldPosition.getY() + 1.05;
                double cz = worldPosition.getZ() + 0.5;
                serverLevel.sendParticles(CURSE_DUST, cx, cy, cz, 12, 0.25, 0.15, 0.25, 0.03);
                serverLevel.sendParticles(ParticleTypes.WITCH, cx, cy, cz, 10, 0.22, 0.18, 0.22, 0.03);
            }
        }
    }

    /**
     * Extracts the ready output (Glimmering Gelatin or Can of Cursed Soda).
     */
    public ItemStack extractOutput() {
        if (!hasOutput()) {
            return ItemStack.EMPTY;
        }
        ItemStack result = readyOutput.createStack();
        readyOutput = OutputKind.NONE;
        setChanged();
        syncBlockStateAndSchedule();
        return result;
    }

    public int computeVisualLevel() {
        if (hasOutput()) {
            return EnchantmentCrucibleBlock.READY_LEVEL;
        }
        if (isSimmering()) {
            return EnchantmentCrucibleBlock.FULL_LEVEL;
        }
        if (storedEssence <= 0 && storedCurses <= 0) {
            return 0;
        }
        float essenceFrac = (float) storedEssence / getEssencePerBatch();
        float curseFrac = (float) storedCurses / getCursesPerBatch();
        float maxFrac = Math.min(0.999F, Math.max(essenceFrac, curseFrac));
        return Math.min(6, Math.max(1, 1 + (int) (maxFrac * 6.0F)));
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
        if (isSimmering()) {
            level.scheduleTick(worldPosition, current.getBlock(), SIMMER_TICKS);
        }
    }

    private void playMeltEffects(boolean curseOnly) {
        if (level == null || level.isClientSide) {
            return;
        }
        float frac = curseOnly
            ? Math.min(1.0F, (float) storedCurses / getCursesPerBatch())
            : Math.min(1.0F, (float) storedEssence / getEssencePerBatch());
        float pitch = (curseOnly ? 0.70F : 0.85F) + frac * 0.45F;
        level.playSound(null, worldPosition, SoundEvents.COMPOSTER_FILL_SUCCESS, SoundSource.BLOCKS, 0.9F, pitch);
        level.playSound(null, worldPosition, SoundEvents.MAGMA_CUBE_SQUISH, SoundSource.BLOCKS, 0.55F, 1.1F + level.random.nextFloat() * 0.2F);

        if (level instanceof ServerLevel serverLevel) {
            double cx = worldPosition.getX() + 0.5;
            double cy = worldPosition.getY() + 0.85;
            double cz = worldPosition.getZ() + 0.5;
            serverLevel.sendParticles(curseOnly ? CURSE_DUST : GELATIN_DUST, cx, cy, cz, 8, 0.22, 0.12, 0.22, 0.02);
            serverLevel.sendParticles(ParticleTypes.FLAME, cx, cy - 0.1, cz, 4, 0.18, 0.08, 0.18, 0.01);
            serverLevel.sendParticles(curseOnly ? ParticleTypes.WITCH : ParticleTypes.ENCHANT, cx, cy + 0.35, cz, 10, 0.25, 0.2, 0.25, 0.25);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide && isSimmering()) {
            level.scheduleTick(worldPosition, getBlockState().getBlock(), SIMMER_TICKS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("StoredEssence", storedEssence);
        tag.putInt("StoredCurses", storedCurses);
        tag.putString("ReadyOutput", readyOutput.name());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("StoredEssence")) {
            storedEssence = Math.max(0, tag.getInt("StoredEssence"));
            storedCurses = Math.max(0, tag.getInt("StoredCurses"));
            String outName = tag.getString("ReadyOutput");
            try {
                readyOutput = outName.isEmpty() ? OutputKind.NONE : OutputKind.valueOf(outName);
            } catch (IllegalArgumentException e) {
                readyOutput = OutputKind.NONE;
            }
        } else {
            // Migrate legacy saves seamlessly
            storedEssence = Math.max(0, tag.getInt("StoredLevels"));
            storedCurses = 0;
            readyOutput = tag.getBoolean("HasOutput") ? OutputKind.GELATIN : OutputKind.NONE;
        }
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
            && !evaluateItem(stack).isEmpty();
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        if (index != OUTPUT_SLOT || direction != Direction.DOWN || !hasOutput()) {
            return false;
        }
        return switch (readyOutput) {
            case GELATIN -> stack.is(ModItems.GLIMMERING_GELATIN.get());
            case CURSED_SODA -> stack.is(ModItems.CURSED_SODA.get());
            case NONE -> false;
        };
    }

    @Override
    public int getContainerSize() {
        return 2;
    }

    @Override
    public boolean isEmpty() {
        return !hasOutput();
    }

    @Override
    public ItemStack getItem(int slot) {
        if (slot == OUTPUT_SLOT && hasOutput()) {
            return readyOutput.createStack();
        }
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (slot == OUTPUT_SLOT && hasOutput() && amount > 0) {
            return extractOutput();
        }
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (slot == OUTPUT_SLOT && hasOutput()) {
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
            if (stack.isEmpty() && hasOutput()) {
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
        return slot == INPUT_SLOT && canAcceptInput() && !evaluateItem(stack).isEmpty();
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void clearContent() {
        storedEssence = 0;
        storedCurses = 0;
        readyOutput = OutputKind.NONE;
        setChanged();
        syncBlockStateAndSchedule();
    }
}
