package com.leclowndu93150.loottickets.network;

import com.leclowndu93150.loottickets.LootTickets;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record RedemptionCenterActionPayload(int containerId, int action, int value) implements CustomPacketPayload {

    public static final int ACTION_SWITCH_TAB = 0;
    public static final int ACTION_SELECT_TRADE = 1;
    public static final int ACTION_TOGGLE_BAG_CATEGORY = 2;

    public static final Type<RedemptionCenterActionPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "redemption_center_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RedemptionCenterActionPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT,
        RedemptionCenterActionPayload::containerId,
        ByteBufCodecs.VAR_INT,
        RedemptionCenterActionPayload::action,
        ByteBufCodecs.VAR_INT,
        RedemptionCenterActionPayload::value,
        RedemptionCenterActionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
