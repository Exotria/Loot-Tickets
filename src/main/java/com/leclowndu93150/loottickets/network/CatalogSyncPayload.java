package com.leclowndu93150.loottickets.network;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.catalog.CatalogKey;
import com.leclowndu93150.loottickets.catalog.DimensionCatalogRegistry;
import com.leclowndu93150.loottickets.catalog.PlayerCatalogData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Syncs the server's per-dimension catalog layout, the player's personal catalog progress,
 * and catalog/printer threshold config values to the client.
 */
public record CatalogSyncPayload(
    List<DimensionCatalogRegistry.DimensionCatalog> dimensions,
    PlayerCatalogData playerData,
    int chestBlueprintCost,
    int mobBlueprintCost,
    int spawnerBlueprintCost,
    int discoveriesPerGelatin,
    int printerGelatinCost
) implements CustomPacketPayload {

    public static final Type<CatalogSyncPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "catalog_sync"));

    public static final StreamCodec<FriendlyByteBuf, CatalogSyncPayload> STREAM_CODEC =
        StreamCodec.of(CatalogSyncPayload::encode, CatalogSyncPayload::decode);

    private static void encode(FriendlyByteBuf buf, CatalogSyncPayload payload) {
        buf.writeVarInt(payload.dimensions.size());
        for (DimensionCatalogRegistry.DimensionCatalog dim : payload.dimensions) {
            buf.writeResourceLocation(dim.dimensionId());
            buf.writeVarInt(dim.entries().size());
            for (CatalogKey key : dim.entries()) {
                CatalogKey.STREAM_CODEC.encode(buf, key);
            }
        }

        Map<String, Integer> counts = payload.playerData.turnInCounts();
        buf.writeVarInt(counts.size());
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            buf.writeUtf(entry.getKey());
            buf.writeVarInt(entry.getValue());
        }
        buf.writeVarInt(payload.playerData.totalDiscoveries());
        buf.writeVarInt(payload.playerData.claimedDiscoveryMilestones());

        Set<ResourceLocation> claimedDims = payload.playerData.claimedDimensions();
        buf.writeVarInt(claimedDims.size());
        for (ResourceLocation dimId : claimedDims) {
            buf.writeResourceLocation(dimId);
        }

        buf.writeVarInt(payload.chestBlueprintCost);
        buf.writeVarInt(payload.mobBlueprintCost);
        buf.writeVarInt(payload.spawnerBlueprintCost);
        buf.writeVarInt(payload.discoveriesPerGelatin);
        buf.writeVarInt(payload.printerGelatinCost);
    }

    private static CatalogSyncPayload decode(FriendlyByteBuf buf) {
        int dimCount = buf.readVarInt();
        List<DimensionCatalogRegistry.DimensionCatalog> dims = new ArrayList<>(dimCount);
        for (int i = 0; i < dimCount; i++) {
            ResourceLocation dimId = buf.readResourceLocation();
            int entryCount = buf.readVarInt();
            List<CatalogKey> entries = new ArrayList<>(entryCount);
            for (int j = 0; j < entryCount; j++) {
                entries.add(CatalogKey.STREAM_CODEC.decode(buf));
            }
            dims.add(new DimensionCatalogRegistry.DimensionCatalog(dimId, List.copyOf(entries)));
        }

        int countSize = buf.readVarInt();
        Map<String, Integer> counts = new LinkedHashMap<>(countSize);
        for (int i = 0; i < countSize; i++) {
            String k = buf.readUtf();
            int v = buf.readVarInt();
            counts.put(k, v);
        }
        int totalDiscoveries = buf.readVarInt();
        int claimedMilestones = buf.readVarInt();

        int claimedDimCount = buf.readVarInt();
        Set<ResourceLocation> claimedDims = new LinkedHashSet<>(claimedDimCount);
        for (int i = 0; i < claimedDimCount; i++) {
            claimedDims.add(buf.readResourceLocation());
        }

        int chestCost = buf.readVarInt();
        int mobCost = buf.readVarInt();
        int spawnerCost = buf.readVarInt();
        int discoveriesPerGelatin = buf.readVarInt();
        int printerGelatinCost = buf.readVarInt();

        return new CatalogSyncPayload(
            List.copyOf(dims),
            new PlayerCatalogData(Map.copyOf(counts), totalDiscoveries, claimedMilestones, Set.copyOf(claimedDims)),
            chestCost,
            mobCost,
            spawnerCost,
            discoveriesPerGelatin,
            printerGelatinCost
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
