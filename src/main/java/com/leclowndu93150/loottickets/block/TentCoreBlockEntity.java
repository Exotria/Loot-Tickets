package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.registry.ModBlockEntities;
import com.leclowndu93150.loottickets.registry.ModBlocks;
import com.leclowndu93150.loottickets.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Center floor mat BlockEntity of a deployed Base in a Box v2 3x3x3 unfolding tent.
 * Houses the tent's working smelting furnace (drops items + XP when packed up), tracks all
 * tent part positions, syncs the furnace block's lit texture, and cleanly packs the entire
 * tent back into 1 Base in a Box v2 item when any block is broken or Shift-right-clicked.
 */
public class TentCoreBlockEntity extends AbstractFurnaceBlockEntity {

    private List<BlockPos> partPositions = new ArrayList<>();
    @Nullable
    private BlockPos furnacePartPos = null;
    private boolean folding = false;

    public TentCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TENT_CORE.get(), pos, state, RecipeType.SMELTING);
    }

    public void setStructureData(List<BlockPos> parts, BlockPos furnacePos) {
        this.partPositions = new ArrayList<>(parts);
        this.furnacePartPos = furnacePos.immutable();
        setChanged();
    }

    public boolean isFolding() {
        return folding;
    }

    public static void tentServerTick(Level level, BlockPos pos, BlockState state, TentCoreBlockEntity be) {
        AbstractFurnaceBlockEntity.serverTick(level, pos, state, be);
        if (be.furnacePartPos != null && level.isLoaded(be.furnacePartPos)) {
            BlockState updatedCore = level.getBlockState(pos);
            boolean lit = updatedCore.hasProperty(AbstractFurnaceBlock.LIT) && updatedCore.getValue(AbstractFurnaceBlock.LIT);
            BlockState furnaceState = level.getBlockState(be.furnacePartPos);
            if (furnaceState.is(ModBlocks.TENT_PART.get())) {
                TentPartBlock.PartRole current = furnaceState.getValue(TentPartBlock.ROLE);
                TentPartBlock.PartRole desired = lit ? TentPartBlock.PartRole.FURNACE_LIT : TentPartBlock.PartRole.FURNACE;
                if ((current == TentPartBlock.PartRole.FURNACE || current == TentPartBlock.PartRole.FURNACE_LIT) && current != desired) {
                    level.setBlock(be.furnacePartPos, furnaceState.setValue(TentPartBlock.ROLE, desired), 3);
                }
            }
        }
    }

    @Nullable
    public static TentCoreBlockEntity findNearestCore(Level level, BlockPos from) {
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos check = from.offset(dx, dy, dz);
                    if (level.getBlockEntity(check) instanceof TentCoreBlockEntity core && !core.isFolding()) {
                        if (core.partPositions.isEmpty() || core.partPositions.contains(from) || check.equals(from)) {
                            return core;
                        }
                    }
                }
            }
        }
        return null;
    }

    public void foldTent(Level level) {
        if (this.folding || level.isClientSide) {
            return;
        }
        this.folding = true;

        BlockPos center = this.worldPosition;
        // Drop furnace contents & earned XP cleanly at the tent center
        Containers.dropContents(level, center, this);
        if (level instanceof ServerLevel serverLevel) {
            this.getRecipesToAwardAndPopExperience(serverLevel, Vec3.atCenterOf(center));
        }

        for (BlockPos p : new ArrayList<>(this.partPositions)) {
            BlockState s = level.getBlockState(p);
            if (s.is(ModBlocks.TENT_PART.get())) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
        }
        if (level.getBlockState(center).is(ModBlocks.TENT_CORE.get())) {
            level.setBlock(center, Blocks.AIR.defaultBlockState(), 3);
        }

        Containers.dropItemStack(
            level,
            center.getX() + 0.5, center.getY() + 0.4, center.getZ() + 0.5,
            new ItemStack(ModItems.BASE_IN_A_BOX_V2.get())
        );

        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.CLOUD, center.getX() + 0.5, center.getY() + 0.8, center.getZ() + 0.5, 22, 1.0, 0.8, 1.0, 0.04);
            serverLevel.playSound(null, center, SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 1.0F, 1.05F);
            serverLevel.playSound(null, center, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.8F, 0.85F);
        }
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.loottickets.tent_furnace");
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return new FurnaceMenu(containerId, inventory, this, this.dataAccess);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        for (BlockPos p : this.partPositions) {
            list.add(LongTag.valueOf(p.asLong()));
        }
        tag.put("TentParts", list);
        if (this.furnacePartPos != null) {
            tag.putLong("FurnacePartPos", this.furnacePartPos.asLong());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.partPositions = new ArrayList<>();
        ListTag list = tag.getList("TentParts", Tag.TAG_LONG);
        for (int i = 0; i < list.size(); i++) {
            this.partPositions.add(BlockPos.of(((LongTag) list.get(i)).getAsLong()));
        }
        this.furnacePartPos = tag.contains("FurnacePartPos") ? BlockPos.of(tag.getLong("FurnacePartPos")) : null;
    }
}
