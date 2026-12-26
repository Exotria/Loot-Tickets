package com.leclowndu93150.loottickets.network;

import com.leclowndu93150.loottickets.LootTickets;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record FriendermanSendPayload(int containerId) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<FriendermanSendPayload> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "frienderman_send"));

    public static final StreamCodec<ByteBuf, FriendermanSendPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, FriendermanSendPayload::containerId,
        FriendermanSendPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
