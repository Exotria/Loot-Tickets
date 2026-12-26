package com.leclowndu93150.loottickets.catalog;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Per-player Ticket Catalog state stored via NeoForge AttachmentType (copied on death).
 * Stores raw integer turn-in counts per ticket so future middle research tiers can be added
 * without migrating player saves.
 */
public record PlayerCatalogData(
    Map<String, Integer> turnInCounts,
    int totalDiscoveries,
    int claimedDiscoveryMilestones,
    Set<ResourceLocation> claimedDimensions
) {

    public static final PlayerCatalogData EMPTY = new PlayerCatalogData(
        Map.of(),
        0,
        0,
        Set.of()
    );

    public static final Codec<PlayerCatalogData> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            Codec.unboundedMap(Codec.STRING, Codec.INT)
                .optionalFieldOf("turn_in_counts", Map.of())
                .forGetter(PlayerCatalogData::turnInCounts),
            Codec.INT.optionalFieldOf("total_discoveries", 0)
                .forGetter(PlayerCatalogData::totalDiscoveries),
            Codec.INT.optionalFieldOf("claimed_discovery_milestones", 0)
                .forGetter(PlayerCatalogData::claimedDiscoveryMilestones),
            ResourceLocation.CODEC.listOf()
                .optionalFieldOf("claimed_dimensions", List.of())
                .xmap(
                    list -> (Set<ResourceLocation>) Collections.unmodifiableSet(new LinkedHashSet<>(list)),
                    set -> new ArrayList<>(set)
                )
                .forGetter(PlayerCatalogData::claimedDimensions)
        ).apply(instance, (counts, discoveries, milestones, dims) -> new PlayerCatalogData(
            Collections.unmodifiableMap(new LinkedHashMap<>(counts)),
            Math.max(0, discoveries),
            Math.max(0, milestones),
            dims
        ))
    );

    public int getTurnInCount(CatalogKey key) {
        return Math.max(0, turnInCounts.getOrDefault(key.encode(), 0));
    }

    public boolean isDiscovered(CatalogKey key) {
        return getTurnInCount(key) >= 1;
    }

    public boolean hasBlueprintUnlocked(CatalogKey key, int threshold) {
        return getTurnInCount(key) >= Math.max(1, threshold);
    }

    public boolean hasBlueprintUnlocked(CatalogKey key) {
        return hasBlueprintUnlocked(key, key.getBlueprintThreshold());
    }

    public boolean hasClaimedDimension(ResourceLocation dimensionId) {
        return claimedDimensions.contains(dimensionId);
    }

    public List<CatalogKey> getUnlockedBlueprints(int chestThreshold, int mobThreshold, int spawnerThreshold) {
        List<CatalogKey> unlocked = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : turnInCounts.entrySet()) {
            int count = entry.getValue();
            if (count <= 0) continue;
            CatalogKey key = CatalogKey.parse(entry.getKey());
            if (key == null) continue;
            int threshold = switch (key.kind()) {
                case CHEST -> chestThreshold;
                case MOB -> mobThreshold;
                case SPAWNER -> spawnerThreshold;
            };
            if (count >= Math.max(1, threshold)) {
                unlocked.add(key);
            }
        }
        Collections.sort(unlocked);
        return unlocked;
    }

    public PlayerCatalogData withAddedTurnIns(Map<CatalogKey, Integer> additions) {
        if (additions.isEmpty()) {
            return this;
        }
        Map<String, Integer> nextCounts = new LinkedHashMap<>(this.turnInCounts);
        int nextDiscoveries = this.totalDiscoveries;
        for (Map.Entry<CatalogKey, Integer> entry : additions.entrySet()) {
            int add = entry.getValue();
            if (add <= 0) continue;
            String encoded = entry.getKey().encode();
            int prev = nextCounts.getOrDefault(encoded, 0);
            if (prev <= 0) {
                nextDiscoveries++;
            }
            nextCounts.put(encoded, prev + add);
        }
        return new PlayerCatalogData(
            Collections.unmodifiableMap(nextCounts),
            nextDiscoveries,
            this.claimedDiscoveryMilestones,
            this.claimedDimensions
        );
    }

    public PlayerCatalogData withClaimedDiscoveryMilestones(int newClaimedMilestones) {
        return new PlayerCatalogData(
            this.turnInCounts,
            this.totalDiscoveries,
            Math.max(this.claimedDiscoveryMilestones, newClaimedMilestones),
            this.claimedDimensions
        );
    }

    public PlayerCatalogData withClaimedDimension(ResourceLocation dimensionId) {
        if (claimedDimensions.contains(dimensionId)) {
            return this;
        }
        Set<ResourceLocation> next = new LinkedHashSet<>(this.claimedDimensions);
        next.add(dimensionId);
        return new PlayerCatalogData(
            this.turnInCounts,
            this.totalDiscoveries,
            this.claimedDiscoveryMilestones,
            Collections.unmodifiableSet(next)
        );
    }
}
