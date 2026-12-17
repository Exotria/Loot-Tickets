package com.leclowndu93150.loottickets.network;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.component.GlowMarkerData;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/**
 * Sent from client GlowMarkerScreen to the server to update the held Glow Marker's settings
 * and optionally edit an existing wall/floor/ceiling mark in-place.
 */
public record UpdateGlowMarkerPayload(
    boolean mainHand,
    GlowMarkerData data,
    Optional<BlockPos> editPos
) implements CustomPacketPayload {

    public static final Type<UpdateGlowMarkerPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "update_glow_marker"));

    public static final StreamCodec<ByteBuf, UpdateGlowMarkerPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, UpdateGlowMarkerPayload::mainHand,
        GlowMarkerData.STREAM_CODEC, UpdateGlowMarkerPayload::data,
        ByteBufCodecs.optional(BlockPos.STREAM_CODEC), UpdateGlowMarkerPayload::editPos,
        UpdateGlowMarkerPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
