package com.leclowndu93150.loottickets.network;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.prize.PrizeTrade;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

public record PrizeTradesSyncPayload(
    boolean enabled,
    boolean spawnerCraftingEnabled,
    int spawnerTradeCost,
    int crucibleLevelsPerBatch,
    List<PrizeTrade> trades
) implements CustomPacketPayload {

    public static final Type<PrizeTradesSyncPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "prize_trades_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PrizeTradesSyncPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL,
        PrizeTradesSyncPayload::enabled,
        ByteBufCodecs.BOOL,
        PrizeTradesSyncPayload::spawnerCraftingEnabled,
        ByteBufCodecs.VAR_INT,
        PrizeTradesSyncPayload::spawnerTradeCost,
        ByteBufCodecs.VAR_INT,
        PrizeTradesSyncPayload::crucibleLevelsPerBatch,
        PrizeTrade.LIST_STREAM_CODEC,
        PrizeTradesSyncPayload::trades,
        PrizeTradesSyncPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
