package com.leclowndu93150.loottickets.network;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.prize.PrizeTrade;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

public record PrizeTradesSyncPayload(
    boolean enabled,
    boolean spawnerCraftingEnabled,
    int spawnerTradeCost,
    boolean mobToSpawnerEnabled,
    int mobToSpawnerCost,
    boolean structureBlockRedemptionEnabled,
    int crucibleLevelsPerBatch,
    int crucibleCursesPerBatch,
    List<PrizeTrade> trades
) implements CustomPacketPayload {

    public static final Type<PrizeTradesSyncPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "prize_trades_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PrizeTradesSyncPayload> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> {
            buf.writeBoolean(payload.enabled);
            buf.writeBoolean(payload.spawnerCraftingEnabled);
            buf.writeVarInt(payload.spawnerTradeCost);
            buf.writeBoolean(payload.mobToSpawnerEnabled);
            buf.writeVarInt(payload.mobToSpawnerCost);
            buf.writeBoolean(payload.structureBlockRedemptionEnabled);
            buf.writeVarInt(payload.crucibleLevelsPerBatch);
            buf.writeVarInt(payload.crucibleCursesPerBatch);
            PrizeTrade.LIST_STREAM_CODEC.encode(buf, payload.trades);
        },
        buf -> new PrizeTradesSyncPayload(
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readVarInt(),
            buf.readBoolean(),
            buf.readVarInt(),
            buf.readBoolean(),
            buf.readVarInt(),
            buf.readVarInt(),
            PrizeTrade.LIST_STREAM_CODEC.decode(buf)
        )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
