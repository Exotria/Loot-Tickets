package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.component.GlowMarkerData;
import com.leclowndu93150.loottickets.component.GlowMarkerSymbol;
import com.leclowndu93150.loottickets.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

/**
 * Non-ticking BlockEntity for chunk-baked GlowSymbolMarkBlock.
 * Feeds (symbol, size, orientation) into NeoForge ModelData for GlowSymbolBakedModel and
 * provides dye color to the registered BlockColor handler.
 */
public class GlowSymbolMarkBlockEntity extends BlockEntity {

    public record RenderKey(GlowMarkerSymbol symbol, int size, Direction orientation) {}

    public static final ModelProperty<RenderKey> RENDER_KEY_PROPERTY = new ModelProperty<>();

    private GlowMarkerSymbol symbol = GlowMarkerSymbol.ARROW_FORWARD;
    private int dyeColorId = DyeColor.YELLOW.getId();
    private int size = GlowMarkerData.SIZE_LARGE;
    private Direction orientation = Direction.NORTH;

    public GlowSymbolMarkBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GLOW_SYMBOL_MARK.get(), pos, state);
    }

    public GlowMarkerSymbol getSymbol() {
        return symbol;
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
            GlowMarkerData.MODE_SYMBOL,
            this.symbol.getId(),
            this.dyeColorId,
            "",
            this.size
        ).sanitized();
    }

    public void setMark(GlowMarkerData data, Direction orientation) {
        GlowMarkerData clean = data == null ? GlowMarkerData.DEFAULT : data.sanitized();
        this.symbol = clean.getSymbol();
        this.dyeColorId = clean.dyeColorId();
        this.size = clean.size();
        this.orientation = (orientation != null && orientation.getAxis().isHorizontal())
            ? orientation
            : Direction.NORTH;
        this.setChanged();
        if (this.level != null) {
            BlockState state = this.getBlockState();
            if (!this.level.isClientSide) {
                this.level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_ALL);
            } else {
                triggerClientRemesh();
            }
        }
    }

    private void triggerClientRemesh() {
        this.requestModelDataUpdate();
        if (this.level != null && this.level.isClientSide) {
            BlockState state = this.getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_IMMEDIATE);
        }
    }

    @Override
    public ModelData getModelData() {
        return ModelData.builder()
            .with(RENDER_KEY_PROPERTY, new RenderKey(this.symbol, this.size, this.orientation))
            .build();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null && this.level.isClientSide) {
            triggerClientRemesh();
        }
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider lookupProvider) {
        super.handleUpdateTag(tag, lookupProvider);
        triggerClientRemesh();
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider lookupProvider) {
        super.onDataPacket(net, pkt, lookupProvider);
        triggerClientRemesh();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Symbol", this.symbol.getId());
        tag.putInt("Color", this.dyeColorId);
        tag.putInt("Size", this.size);
        tag.putString("Orientation", this.orientation.getName());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.symbol = GlowMarkerSymbol.byId(tag.getString("Symbol"));
        this.dyeColorId = tag.contains("Color")
            ? Math.max(0, Math.min(15, tag.getInt("Color")))
            : DyeColor.YELLOW.getId();
        this.size = tag.contains("Size")
            ? Math.max(GlowMarkerData.SIZE_SMALL, Math.min(GlowMarkerData.SIZE_XL, tag.getInt("Size")))
            : GlowMarkerData.SIZE_LARGE;
        Direction parsed = Direction.byName(tag.getString("Orientation"));
        this.orientation = (parsed != null && parsed.getAxis().isHorizontal()) ? parsed : Direction.NORTH;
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
