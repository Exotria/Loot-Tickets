package com.leclowndu93150.loottickets.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * Stores the target structure ID for a redeemed Structure Material Crate (StructureBlockBagItem).
 */
public record StructureBagData(ResourceLocation structureId) {

    public static final Codec<StructureBagData> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            ResourceLocation.CODEC.fieldOf("structure_id").forGetter(StructureBagData::structureId)
        ).apply(instance, StructureBagData::new)
    );

    public static final StreamCodec<ByteBuf, StructureBagData> STREAM_CODEC = StreamCodec.composite(
        ResourceLocation.STREAM_CODEC, StructureBagData::structureId,
        StructureBagData::new
    );
}
