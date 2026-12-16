package com.leclowndu93150.loottickets.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

public record SpawnerTicketData(ResourceLocation entityType) {

    public static final Codec<SpawnerTicketData> CODEC = RecordCodecBuilder.create(
        instance -> instance.group(
            ResourceLocation.CODEC
                .fieldOf("entity_type")
                .forGetter(SpawnerTicketData::entityType)
        ).apply(instance, SpawnerTicketData::new)
    );

    public static final StreamCodec<ByteBuf, SpawnerTicketData> STREAM_CODEC = StreamCodec.composite(
        ResourceLocation.STREAM_CODEC,
        SpawnerTicketData::entityType,
        SpawnerTicketData::new
    );
}
