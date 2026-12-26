package com.leclowndu93150.loottickets.network;

import com.leclowndu93150.loottickets.LootTickets;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

public record CatalogActionPayload(
    int containerId,
    int action,
    Optional<ResourceLocation> dimensionId
) implements CustomPacketPayload {

    public static final int ACTION_CATALOG_NEW = 0;
    public static final int ACTION_FEED_BLUEPRINTS = 1;
    public static final int ACTION_CLAIM_TROPHY = 2;

    public static final Type<CatalogActionPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "catalog_action"));

    public static final StreamCodec<FriendlyByteBuf, CatalogActionPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT,
        CatalogActionPayload::containerId,
        ByteBufCodecs.VAR_INT,
        CatalogActionPayload::action,
        ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC),
        CatalogActionPayload::dimensionId,
        CatalogActionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
