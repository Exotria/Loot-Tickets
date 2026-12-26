package com.leclowndu93150.loottickets.catalog;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.mixin.LootTableAccessor;
import com.leclowndu93150.loottickets.util.LootTableStructureResolver;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Builds and caches the per-dimension completionist ticket catalog for Overworld, Nether, End,
 * and any biome-discovered modded dimensions.
 *
 * Excludes unobtainable / non-chest tables (such as spawn_bonus_chest, Trial Vault reward tables,
 * jungle_temple_dispenser, and archaeology tables) as well as bosses and mobs with empty loot tables.
 */
public final class DimensionCatalogRegistry {

    public static final ResourceLocation OVERWORLD = Level.OVERWORLD.location();
    public static final ResourceLocation NETHER = Level.NETHER.location();
    public static final ResourceLocation END = Level.END.location();

    public record DimensionCatalog(ResourceLocation dimensionId, List<CatalogKey> entries) {
        public int totalCount() {
            return entries.size();
        }
    }

    private static final Set<String> EXCLUDED_VANILLA_CHEST_PATHS = Set.of(
        "chests/spawn_bonus_chest",
        "chests/jungle_temple_dispenser"
    );

    private static final Set<String> NETHER_CHEST_PATHS = Set.of(
        "chests/nether_bridge",
        "chests/bastion_bridge",
        "chests/bastion_hoglin_stable",
        "chests/bastion_other",
        "chests/bastion_treasure"
    );

    private static final Set<String> END_CHEST_PATHS = Set.of(
        "chests/end_city_treasure"
    );

    private static final Set<String> EXCLUDED_VANILLA_ENTITY_PATHS = Set.of(
        "entities/ender_dragon",
        "entities/wither",
        "entities/player",
        "entities/armor_stand",
        "entities/giant",
        "entities/illusioner",
        "entities/zombie_horse"
    );

    private static final Set<String> NETHER_ENTITY_PATHS = Set.of(
        "entities/blaze",
        "entities/ghast",
        "entities/magma_cube",
        "entities/hoglin",
        "entities/piglin",
        "entities/piglin_brute",
        "entities/strider",
        "entities/wither_skeleton",
        "entities/zoglin",
        "entities/zombified_piglin"
    );

    private static final Set<String> END_ENTITY_PATHS = Set.of(
        "entities/enderman",
        "entities/endermite",
        "entities/shulker"
    );

    private static final List<String> OVERWORLD_VANILLA_SPAWNERS = List.of(
        "zombie", "skeleton", "spider", "cave_spider", "silverfish"
    );

    private static final List<String> NETHER_VANILLA_SPAWNERS = List.of(
        "blaze", "magma_cube"
    );

    private static volatile List<DimensionCatalog> currentCatalogs = List.of();
    private static volatile Map<ResourceLocation, DimensionCatalog> catalogByDim = Map.of();

    private DimensionCatalogRegistry() {}

    public static List<DimensionCatalog> getDimensionCatalogs() {
        return currentCatalogs;
    }

    public static DimensionCatalog getCatalog(ResourceLocation dimensionId) {
        return catalogByDim.get(dimensionId);
    }

    public static void clear() {
        currentCatalogs = List.of();
        catalogByDim = Map.of();
    }

    public static void rebuild(MinecraftServer server) {
        if (server == null) {
            return;
        }
        try {
            Map<ResourceLocation, Set<CatalogKey>> entriesByDim = new LinkedHashMap<>();
            entriesByDim.put(OVERWORLD, new LinkedHashSet<>());
            entriesByDim.put(NETHER, new LinkedHashSet<>());
            entriesByDim.put(END, new LinkedHashSet<>());

            // Collect biome sets for all registered dimensions (including modded dimensions)
            Map<ResourceLocation, Set<ResourceLocation>> biomesByDim = new LinkedHashMap<>();
            Registry<LevelStem> stemRegistry = server.registryAccess().registryOrThrow(Registries.LEVEL_STEM);
            for (Map.Entry<ResourceKey<LevelStem>, LevelStem> stemEntry : stemRegistry.entrySet()) {
                ResourceLocation dimId = stemEntry.getKey().location();
                Set<ResourceLocation> dimBiomes = new HashSet<>();
                try {
                    Set<Holder<Biome>> possible = stemEntry.getValue().generator().getBiomeSource().possibleBiomes();
                    for (Holder<Biome> holder : possible) {
                        holder.unwrapKey().ifPresent(key -> dimBiomes.add(key.location()));
                    }
                } catch (Exception ignored) {
                }
                biomesByDim.put(dimId, dimBiomes);
                entriesByDim.computeIfAbsent(dimId, k -> new LinkedHashSet<>());
            }

            // Build lookup: structureId -> native dimension(s) via Structure.biomes()
            Map<ResourceLocation, ResourceLocation> moddedStructureDim = new HashMap<>();
            Registry<Structure> structureRegistry = server.registryAccess().registryOrThrow(Registries.STRUCTURE);
            for (Map.Entry<ResourceKey<Structure>, Structure> entry : structureRegistry.entrySet()) {
                ResourceLocation structId = entry.getKey().location();
                if ("minecraft".equals(structId.getNamespace())) {
                    continue;
                }
                ResourceLocation matchedDim = resolveDimensionForBiomeSet(entry.getValue().biomes(), biomesByDim);
                if (matchedDim != null) {
                    moddedStructureDim.put(structId, matchedDim);
                }
            }

            // Build lookup: modded entity loot table -> native dimension via Biome mob spawn settings
            Map<ResourceLocation, ResourceLocation> moddedEntityTableDim = new HashMap<>();
            Registry<Biome> biomeRegistry = server.registryAccess().registryOrThrow(Registries.BIOME);
            for (Map.Entry<ResourceLocation, Set<ResourceLocation>> dimEntry : biomesByDim.entrySet()) {
                ResourceLocation dimId = dimEntry.getKey();
                boolean isModdedDim = !dimId.equals(OVERWORLD) && !dimId.equals(NETHER) && !dimId.equals(END);
                for (ResourceLocation biomeId : dimEntry.getValue()) {
                    Biome biome = biomeRegistry.get(biomeId);
                    if (biome == null) continue;
                    MobSpawnSettings mobSettings = biome.getMobSettings();
                    for (MobCategory cat : MobCategory.values()) {
                        for (MobSpawnSettings.SpawnerData spawnerData : mobSettings.getMobs(cat).unwrap()) {
                            EntityType<?> type = spawnerData.type;
                            ResourceLocation entityId = BuiltInRegistries.ENTITY_TYPE.getKey(type);
                            if ("minecraft".equals(entityId.getNamespace())) {
                                continue;
                            }
                            ResourceKey<LootTable> lootKey = type.getDefaultLootTable();
                            if (lootKey != null) {
                                // Prefer modded dimension over Overworld if entity spawns in a modded dim
                                if (isModdedDim || !moddedEntityTableDim.containsKey(lootKey.location())) {
                                    moddedEntityTableDim.put(lootKey.location(), dimId);
                                }
                            }
                        }
                    }
                }
            }

            // Map chest loot table -> structure IDs from resolver for modded chest dimension routing
            Map<ResourceLocation, List<String>> structuresByTable = LootTableStructureResolver.getResolvedStructures();

            // 1. Chest and Entity loot tables from reloadable registry
            Registry<LootTable> lootRegistry = server.reloadableRegistries().get().registryOrThrow(Registries.LOOT_TABLE);
            lootRegistry.holders().forEach(holder -> {
                ResourceLocation id = holder.key().location();
                LootTable table = holder.value();
                if (!hasLootPools(table)) {
                    return;
                }

                if (table.getParamSet() == LootContextParamSets.CHEST) {
                    if (isExcludedChestTable(id)) {
                        return;
                    }
                    ResourceLocation targetDim = resolveChestDimension(id, structuresByTable, moddedStructureDim);
                    entriesByDim.computeIfAbsent(targetDim, k -> new LinkedHashSet<>()).add(CatalogKey.chest(id));
                } else if (table.getParamSet() == LootContextParamSets.ENTITY) {
                    if (isExcludedEntityTable(id)) {
                        return;
                    }
                    ResourceLocation targetDim = resolveEntityDimension(id, moddedEntityTableDim);
                    entriesByDim.computeIfAbsent(targetDim, k -> new LinkedHashSet<>()).add(CatalogKey.mob(id));
                }
            });

            // 2. Spawners (vanilla curated + any modded spawners discovered in structures)
            if (Config.enableSpawnerTickets) {
                for (String entityPath : OVERWORLD_VANILLA_SPAWNERS) {
                    ResourceLocation entityId = ResourceLocation.withDefaultNamespace(entityPath);
                    if (BuiltInRegistries.ENTITY_TYPE.containsKey(entityId)) {
                        entriesByDim.get(OVERWORLD).add(CatalogKey.spawner(entityId));
                    }
                }
                for (String entityPath : NETHER_VANILLA_SPAWNERS) {
                    ResourceLocation entityId = ResourceLocation.withDefaultNamespace(entityPath);
                    if (BuiltInRegistries.ENTITY_TYPE.containsKey(entityId)) {
                        entriesByDim.get(NETHER).add(CatalogKey.spawner(entityId));
                    }
                }

                // Include modded spawners discovered by LootTableStructureResolver
                for (Map.Entry<ResourceLocation, ResourceLocation> structDimEntry : moddedStructureDim.entrySet()) {
                    ResourceLocation structId = structDimEntry.getKey();
                    ResourceLocation dimId = structDimEntry.getValue();
                    List<ResourceLocation> spawners = LootTableStructureResolver.getSpawnerEntitiesForStructures(
                        server.overworld(),
                        List.of(structId)
                    );
                    for (ResourceLocation entityId : spawners) {
                        if (!"minecraft".equals(entityId.getNamespace())) {
                            entriesByDim.computeIfAbsent(dimId, k -> new LinkedHashSet<>()).add(CatalogKey.spawner(entityId));
                        }
                    }
                }
            }

            // Build sorted immutable list: Overworld, Nether, End first, then non-empty modded dims alphabetically
            List<DimensionCatalog> list = new ArrayList<>();
            Map<ResourceLocation, DimensionCatalog> byDim = new LinkedHashMap<>();

            List<ResourceLocation> orderedDims = new ArrayList<>();
            orderedDims.add(OVERWORLD);
            orderedDims.add(NETHER);
            orderedDims.add(END);
            entriesByDim.keySet().stream()
                .filter(d -> !d.equals(OVERWORLD) && !d.equals(NETHER) && !d.equals(END))
                .sorted(ResourceLocation::compareTo)
                .forEach(orderedDims::add);

            for (ResourceLocation dimId : orderedDims) {
                Set<CatalogKey> raw = entriesByDim.getOrDefault(dimId, Set.of());
                boolean isVanilla = dimId.equals(OVERWORLD) || dimId.equals(NETHER) || dimId.equals(END);
                if (!isVanilla && raw.isEmpty()) {
                    continue;
                }
                List<CatalogKey> sorted = new ArrayList<>(raw);
                Collections.sort(sorted);
                DimensionCatalog catalog = new DimensionCatalog(dimId, Collections.unmodifiableList(sorted));
                list.add(catalog);
                byDim.put(dimId, catalog);
            }

            currentCatalogs = Collections.unmodifiableList(list);
            catalogByDim = Collections.unmodifiableMap(byDim);
            LootTickets.LOGGER.info("Loot Tickets: Built dimension catalogs across {} dimensions.", currentCatalogs.size());
        } catch (Exception ex) {
            LootTickets.LOGGER.warn("Loot Tickets: Failed to build dimension catalogs", ex);
        }
    }

    private static boolean hasLootPools(LootTable table) {
        if (table == null || table == LootTable.EMPTY) {
            return false;
        }
        var pools = ((LootTableAccessor) table).getPools();
        return pools != null && !pools.isEmpty();
    }

    private static boolean isExcludedChestTable(ResourceLocation id) {
        String path = id.getPath();
        if (path.startsWith("archaeology/") || path.contains("/archaeology/")) {
            return true;
        }
        if ("minecraft".equals(id.getNamespace())) {
            if (EXCLUDED_VANILLA_CHEST_PATHS.contains(path)) {
                return true;
            }
            // Exclude Trial Vault reward tables (chests/trial_chambers/reward*) — vaults are not extractable chests
            if (path.startsWith("chests/trial_chambers/reward")) {
                return true;
            }
        }
        return false;
    }

    private static boolean isExcludedEntityTable(ResourceLocation id) {
        String path = id.getPath();
        if ("minecraft".equals(id.getNamespace())) {
            if (EXCLUDED_VANILLA_ENTITY_PATHS.contains(path)) {
                return true;
            }
            // Sheep wool color sub-tables (entities/sheep/white, etc.) duplicate entities/sheep
            if (path.startsWith("entities/sheep/")) {
                return true;
            }
        }
        // Check entity blacklist if path matches entities/<entity>
        if (path.startsWith("entities/")) {
            ResourceLocation guessEntityId = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), path.substring("entities/".length()));
            if (!Config.isEntityAllowedForMobExtraction(guessEntityId)) {
                return true;
            }
        }
        return false;
    }

    private static ResourceLocation resolveChestDimension(
        ResourceLocation tableId,
        Map<ResourceLocation, List<String>> structuresByTable,
        Map<ResourceLocation, ResourceLocation> moddedStructureDim
    ) {
        if ("minecraft".equals(tableId.getNamespace())) {
            String path = tableId.getPath();
            if (NETHER_CHEST_PATHS.contains(path)) {
                return NETHER;
            }
            if (END_CHEST_PATHS.contains(path)) {
                return END;
            }
            return OVERWORLD;
        }
        List<String> structs = structuresByTable.get(tableId);
        if (structs != null) {
            ResourceLocation fallback = null;
            for (String s : structs) {
                ResourceLocation structId = ResourceLocation.tryParse(s);
                if (structId == null) continue;
                ResourceLocation dim = moddedStructureDim.get(structId);
                if (dim != null) {
                    if (!dim.equals(OVERWORLD)) {
                        return dim;
                    }
                    fallback = dim;
                }
            }
            if (fallback != null) {
                return fallback;
            }
        }
        return OVERWORLD;
    }

    private static ResourceLocation resolveEntityDimension(
        ResourceLocation tableId,
        Map<ResourceLocation, ResourceLocation> moddedEntityTableDim
    ) {
        if ("minecraft".equals(tableId.getNamespace())) {
            String path = tableId.getPath();
            if (NETHER_ENTITY_PATHS.contains(path)) {
                return NETHER;
            }
            if (END_ENTITY_PATHS.contains(path)) {
                return END;
            }
            return OVERWORLD;
        }
        return moddedEntityTableDim.getOrDefault(tableId, OVERWORLD);
    }

    private static ResourceLocation resolveDimensionForBiomeSet(
        HolderSet<Biome> biomes,
        Map<ResourceLocation, Set<ResourceLocation>> biomesByDim
    ) {
        if (biomes == null) {
            return null;
        }
        Set<ResourceLocation> targetBiomes = new HashSet<>();
        for (Holder<Biome> holder : biomes) {
            holder.unwrapKey().ifPresent(k -> targetBiomes.add(k.location()));
        }
        if (targetBiomes.isEmpty()) {
            return null;
        }
        // Prefer modded dimensions first, then Nether/End, then Overworld
        ResourceLocation vanillaMatch = null;
        for (Map.Entry<ResourceLocation, Set<ResourceLocation>> entry : biomesByDim.entrySet()) {
            ResourceLocation dimId = entry.getKey();
            Set<ResourceLocation> dimBiomes = entry.getValue();
            boolean overlaps = false;
            for (ResourceLocation b : targetBiomes) {
                if (dimBiomes.contains(b)) {
                    overlaps = true;
                    break;
                }
            }
            if (overlaps) {
                boolean isVanilla = dimId.equals(OVERWORLD) || dimId.equals(NETHER) || dimId.equals(END);
                if (!isVanilla) {
                    return dimId;
                }
                if (vanillaMatch == null || vanillaMatch.equals(OVERWORLD)) {
                    vanillaMatch = dimId;
                }
            }
        }
        return vanillaMatch;
    }

    public static String formatDimensionName(ResourceLocation dimId) {
        if (OVERWORLD.equals(dimId)) return "Overworld";
        if (NETHER.equals(dimId)) return "The Nether";
        if (END.equals(dimId)) return "The End";
        String path = dimId.getPath();
        String[] words = path.split("[_/]");
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (w.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(w.charAt(0)));
            if (w.length() > 1) sb.append(w.substring(1));
        }
        return sb.toString();
    }
}
