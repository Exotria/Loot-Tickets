package com.leclowndu93150.loottickets.network;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.component.GlowMarkerData;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Sent from client GlowMarkerScreen to the server to update the held Glow Marker's settings.
 */
public record UpdateGlowMarkerPayload(boolean mainHand, GlowMarkerData data) implements CustomPacketPayload {

    public static final Type<UpdateGlowMarkerPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "update_glow_marker"));

    public static final StreamCodec<ByteBuf, UpdateGlowMarkerPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, UpdateGlowMarkerPayload::mainHand,
        GlowMarkerData.STREAM_CODEC, UpdateGlowMarkerPayload::data,
        UpdateGlowMarkerPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
