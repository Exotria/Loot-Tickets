package com.leclowndu93150.loottickets.network;

import com.leclowndu93150.loottickets.LootTickets;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record TrashHopperActionPayload(int containerId, int action) implements CustomPacketPayload {

    public static final int ACTION_CLEAR_FILTER = 0;

    public static final Type<TrashHopperActionPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "trash_hopper_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TrashHopperActionPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT,
        TrashHopperActionPayload::containerId,
        ByteBufCodecs.VAR_INT,
        TrashHopperActionPayload::action,
        TrashHopperActionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
