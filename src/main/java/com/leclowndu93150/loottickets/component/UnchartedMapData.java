package com.leclowndu93150.loottickets.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * Stores deferred ExplorationMapFunction parameters so ticket redemption never stalls the server
 * with structure searches; right-clicking the Uncharted Map runs the search on demand.
 */
public record UnchartedMapData(
    ResourceLocation destinationTag,
    ResourceLocation decorationId,
    byte zoom,
    int searchRadius,
    boolean skipKnownStructures
) {
    public static final UnchartedMapData DEFAULT_BURIED_TREASURE = new UnchartedMapData(
        ResourceLocation.withDefaultNamespace("on_treasure_maps"),
        ResourceLocation.withDefaultNamespace("red_x"),
        (byte) 1,
        50,
        false
    );

    public static final Codec<UnchartedMapData> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            ResourceLocation.CODEC.fieldOf("destination").forGetter(UnchartedMapData::destinationTag),
            ResourceLocation.CODEC.optionalFieldOf("decoration", ResourceLocation.withDefaultNamespace("red_x"))
                .forGetter(UnchartedMapData::decorationId),
            Codec.BYTE.optionalFieldOf("zoom", (byte) 2).forGetter(UnchartedMapData::zoom),
            Codec.INT.optionalFieldOf("search_radius", 50).forGetter(UnchartedMapData::searchRadius),
            Codec.BOOL.optionalFieldOf("skip_existing_chunks", true).forGetter(UnchartedMapData::skipKnownStructures)
        ).apply(instance, UnchartedMapData::new)
    );

    public static final StreamCodec<ByteBuf, UnchartedMapData> STREAM_CODEC = StreamCodec.composite(
        ResourceLocation.STREAM_CODEC, UnchartedMapData::destinationTag,
        ResourceLocation.STREAM_CODEC, UnchartedMapData::decorationId,
        ByteBufCodecs.BYTE, UnchartedMapData::zoom,
        ByteBufCodecs.VAR_INT, UnchartedMapData::searchRadius,
        ByteBufCodecs.BOOL, UnchartedMapData::skipKnownStructures,
        UnchartedMapData::new
    );
}
