package com.leclowndu93150.loottickets.network;

import com.leclowndu93150.loottickets.LootTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * On-demand S2C packet sent only when a player right-clicks a Trail Flag with Trail Sight enabled.
 * Zero idle network traffic.
 */
public record TrailSplinePayload(
    ResourceLocation dimensionId,
    List<BlockPos> waypoints,
    boolean forward
) implements CustomPacketPayload {

    public static final Type<TrailSplinePayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "trail_spline"));

    public static final StreamCodec<FriendlyByteBuf, TrailSplinePayload> STREAM_CODEC = StreamCodec.composite(
        ResourceLocation.STREAM_CODEC,
        TrailSplinePayload::dimensionId,
        BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()),
        TrailSplinePayload::waypoints,
        ByteBufCodecs.BOOL,
        TrailSplinePayload::forward,
        TrailSplinePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
