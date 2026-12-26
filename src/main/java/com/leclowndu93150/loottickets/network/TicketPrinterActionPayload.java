package com.leclowndu93150.loottickets.network;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.catalog.CatalogKey;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

public record TicketPrinterActionPayload(
    int containerId,
    Optional<CatalogKey> selectedBlueprint
) implements CustomPacketPayload {

    public static final Type<TicketPrinterActionPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "ticket_printer_action"));

    public static final StreamCodec<FriendlyByteBuf, TicketPrinterActionPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT,
        TicketPrinterActionPayload::containerId,
        ByteBufCodecs.optional(CatalogKey.STREAM_CODEC),
        TicketPrinterActionPayload::selectedBlueprint,
        TicketPrinterActionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
