package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.component.GlowMarkerData;
import com.leclowndu93150.loottickets.component.GlowMarkerSymbol;
import com.leclowndu93150.loottickets.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Non-ticking BlockEntity for GlowTextMarkBlock.
 * Stores text, dye color, size, and floor/ceiling orientation, plus a client-only layout cache
 * invalidated on edit/load so GlowTextMarkBlockEntityRenderer allocates zero objects per frame.
 */
public class GlowTextMarkBlockEntity extends BlockEntity {

    private String text = "";
    private int dyeColorId = DyeColor.YELLOW.getId();
    private int size = GlowMarkerData.SIZE_LARGE;
    private Direction orientation = Direction.NORTH;

    // Client-side render layout cache (lazily populated by GlowTextMarkBlockEntityRenderer)
    @Nullable
    private List<FormattedCharSequence> cachedLines;
    @Nullable
    private float[] cachedLineOffsets;
    private float cachedScale;
    private float cachedStartY;

    public GlowTextMarkBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GLOW_TEXT_MARK.get(), pos, state);
    }

    public String getText() {
        return text;
    }

    public int getDyeColorId() {
        return dyeColorId;
    }

    public int getSize() {
        return size;
    }

    public Direction getOrientation() {
        return orientation;
    }

    public int getGlowRgb() {
        return GlowMarkerData.getGlowRgbForDye(DyeColor.byId(Math.max(0, Math.min(15, this.dyeColorId))));
    }

    public int getOutlineRgb() {
        DyeColor dye = DyeColor.byId(Math.max(0, Math.min(15, this.dyeColorId)));
        if (dye == DyeColor.BLACK) {
            return 0x5C6478;
        }
        int rgb = GlowMarkerData.getGlowRgbForDye(dye);
        int r = (int) (((rgb >> 16) & 0xFF) * 0.28F);
        int g = (int) (((rgb >> 8) & 0xFF) * 0.28F);
        int b = (int) ((rgb & 0xFF) * 0.28F);
        return (r << 16) | (g << 8) | b;
    }

    public GlowMarkerData toMarkerData() {
        return new GlowMarkerData(
            GlowMarkerData.MODE_TEXT,
            GlowMarkerSymbol.ARROW_FORWARD.getId(),
            this.dyeColorId,
            this.text,
            this.size
        ).sanitized();
    }

    public void setMark(GlowMarkerData data, Direction orientation) {
        GlowMarkerData clean = data == null ? GlowMarkerData.DEFAULT : data.sanitized();
        this.text = clean.text();
        this.dyeColorId = clean.dyeColorId();
        this.size = clean.size();
        this.orientation = (orientation != null && orientation.getAxis().isHorizontal())
            ? orientation
            : Direction.NORTH;
        invalidateLayoutCache();
        this.setChanged();
        if (this.level != null && !this.level.isClientSide) {
            BlockState state = this.getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_ALL);
        }
    }

    public void invalidateLayoutCache() {
        this.cachedLines = null;
        this.cachedLineOffsets = null;
    }

    public boolean hasLayoutCache() {
        return this.cachedLines != null && this.cachedLineOffsets != null;
    }

    public void setLayoutCache(List<FormattedCharSequence> lines, float[] lineOffsets, float scale, float startY) {
        this.cachedLines = lines;
        this.cachedLineOffsets = lineOffsets;
        this.cachedScale = scale;
        this.cachedStartY = startY;
    }

    @Nullable
    public List<FormattedCharSequence> getCachedLines() {
        return cachedLines;
    }

    @Nullable
    public float[] getCachedLineOffsets() {
        return cachedLineOffsets;
    }

    public float getCachedScale() {
        return cachedScale;
    }

    public float getCachedStartY() {
        return cachedStartY;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Text", this.text);
        tag.putInt("Color", this.dyeColorId);
        tag.putInt("Size", this.size);
        tag.putString("Orientation", this.orientation.getName());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        String raw = tag.getString("Text").replace("\r\n", "\n").replace('\r', '\n');
        if (raw.length() > GlowMarkerData.MAX_TEXT_LENGTH) {
            raw = raw.substring(0, GlowMarkerData.MAX_TEXT_LENGTH);
        }
        this.text = raw;
        this.dyeColorId = tag.contains("Color")
            ? Math.max(0, Math.min(15, tag.getInt("Color")))
            : DyeColor.YELLOW.getId();
        this.size = tag.contains("Size")
            ? Math.max(GlowMarkerData.SIZE_SMALL, Math.min(GlowMarkerData.SIZE_XL, tag.getInt("Size")))
            : GlowMarkerData.SIZE_LARGE;
        Direction parsed = Direction.byName(tag.getString("Orientation"));
        this.orientation = (parsed != null && parsed.getAxis().isHorizontal()) ? parsed : Direction.NORTH;
        invalidateLayoutCache();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        this.saveAdditional(tag, registries);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
