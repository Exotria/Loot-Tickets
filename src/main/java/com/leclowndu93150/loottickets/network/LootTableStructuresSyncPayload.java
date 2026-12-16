package com.leclowndu93150.loottickets.network;

import com.leclowndu93150.loottickets.LootTickets;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public record LootTableStructuresSyncPayload(
    Map<ResourceLocation, List<String>> structures
) implements CustomPacketPayload {

    public static final Type<LootTableStructuresSyncPayload> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "loot_table_structures_sync")
    );

    public static final StreamCodec<ByteBuf, LootTableStructuresSyncPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.map(
            HashMap::new,
            ResourceLocation.STREAM_CODEC,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list())
        ),
        LootTableStructuresSyncPayload::structures,
        LootTableStructuresSyncPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
