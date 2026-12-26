package com.leclowndu93150.loottickets.network;

import com.leclowndu93150.loottickets.LootTickets;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record PrizeCounterActionPayload(int containerId, int tradeIndex) implements CustomPacketPayload {

    public static final Type<PrizeCounterActionPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "prize_counter_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PrizeCounterActionPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT,
        PrizeCounterActionPayload::containerId,
        ByteBufCodecs.VAR_INT,
        PrizeCounterActionPayload::tradeIndex,
        PrizeCounterActionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
