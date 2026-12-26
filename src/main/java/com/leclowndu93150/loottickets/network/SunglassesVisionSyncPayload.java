package com.leclowndu93150.loottickets.network;

import com.leclowndu93150.loottickets.LootTickets;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * S2C payload synced once per second ONLY to players wearing Chilled Sunglasses with
 * Chest Vision and/or Structure Sight enabled. Contains nearby chest positions and
 * structure markers discovered purely from already-loaded chunks.
 */
public record SunglassesVisionSyncPayload(
    ResourceLocation dimensionId,
    List<BlockPos> unopenedLootChests,
    List<BlockPos> normalChests,
    List<StructureMarker> structures
) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<SunglassesVisionSyncPayload> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "sunglasses_vision_sync"));

    public record StructureMarker(BlockPos center, String displayName) {
        public static final StreamCodec<ByteBuf, StructureMarker> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, StructureMarker::center,
            ByteBufCodecs.STRING_UTF8, StructureMarker::displayName,
            StructureMarker::new
        );
    }

    public static final StreamCodec<ByteBuf, SunglassesVisionSyncPayload> STREAM_CODEC = StreamCodec.composite(
        ResourceLocation.STREAM_CODEC, SunglassesVisionSyncPayload::dimensionId,
        BlockPos.STREAM_CODEC.apply(ByteBufCodecs.collection(ArrayList::new)), SunglassesVisionSyncPayload::unopenedLootChests,
        BlockPos.STREAM_CODEC.apply(ByteBufCodecs.collection(ArrayList::new)), SunglassesVisionSyncPayload::normalChests,
        StructureMarker.STREAM_CODEC.apply(ByteBufCodecs.collection(ArrayList::new)), SunglassesVisionSyncPayload::structures,
        SunglassesVisionSyncPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
