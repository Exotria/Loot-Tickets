package com.leclowndu93150.loottickets.util;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.network.ModNetworking;
import net.minecraft.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.TagType;
import net.minecraft.nbt.visitors.SkipAll;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.InputStream;
import java.io.Reader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Resolves chest loot tables to the structure(s) where they can spawn.
 *
 * Vanilla chest loot tables are mapped instantaneously via a curated lookup table.
 * Modded (and custom datapack) structures are discovered asynchronously off the main thread
 * by walking structure JSONs -> template pools -> streaming NBT template scans (using
 * {@link SkipAll} so no full NBT trees or BlockStates are ever allocated in memory).
 */
public final class LootTableStructureResolver {

    private static final ResourceLocation EMPTY_POOL = ResourceLocation.withDefaultNamespace("empty");

    private static final Map<ResourceLocation, List<String>> VANILLA_TABLE_STRUCTURES = buildVanillaTableMap();
    private static final Set<String> KNOWN_VANILLA_STRUCTURE_PATHS = Set.of(
        "ancient_city",
        "bastion_remnant",
        "buried_treasure",
        "desert_pyramid",
        "end_city",
        "fortress",
        "igloo",
        "jungle_pyramid",
        "mansion",
        "mineshaft",
        "mineshaft_mesa",
        "monument",
        "nether_fossil",
        "ocean_ruin_cold",
        "ocean_ruin_warm",
        "pillager_outpost",
        "ruined_portal",
        "ruined_portal_desert",
        "ruined_portal_jungle",
        "ruined_portal_mountain",
        "ruined_portal_nether",
        "ruined_portal_ocean",
        "ruined_portal_swamp",
        "shipwreck",
        "shipwreck_beached",
        "stronghold",
        "swamp_hut",
        "trail_ruins",
        "trial_chambers",
        "village_desert",
        "village_plains",
        "village_savanna",
        "village_snowy",
        "village_taiga"
    );

    private static final Set<String> STRUCTURE_POOL_KEYS = Set.of(
        "start_pool", "pool", "pools", "jigsaw_pool"
    );

    private static final Set<String> STRUCTURE_TEMPLATE_KEYS = Set.of(
        "template", "templates"
    );

    private static volatile Map<ResourceLocation, List<String>> resolvedStructures = VANILLA_TABLE_STRUCTURES;
    private static final AtomicInteger scanGeneration = new AtomicInteger(0);

    private LootTableStructureResolver() {}

    /**
     * Returns the current mapping of loot table ID -> display names or structure ResourceLocation strings.
     * Always contains at least the vanilla mapping, even before an async modded scan completes.
     */
    public static Map<ResourceLocation, List<String>> getResolvedStructures() {
        return resolvedStructures;
    }

    /**
     * Looks up vanilla fallback names directly for any vanilla chest loot table (including prefix matches
     * like trial_chambers/* or village/*) so newly added vanilla sub-tables are also covered.
     */
    public static List<String> getVanillaFallback(ResourceLocation lootTable) {
        List<String> exact = VANILLA_TABLE_STRUCTURES.get(lootTable);
        if (exact != null) {
            return exact;
        }
        if ("minecraft".equals(lootTable.getNamespace())) {
            String path = lootTable.getPath();
            if (path.startsWith("chests/trial_chambers/")) {
                return List.of("Trial Chambers");
            }
            if (path.startsWith("chests/village/")) {
                return List.of("Village");
            }
            if (path.startsWith("chests/bastion_")) {
                return List.of("Bastion Remnant");
            }
            if (path.startsWith("chests/stronghold_")) {
                return List.of("Stronghold");
            }
            if (path.startsWith("chests/shipwreck_")) {
                return List.of("Shipwreck");
            }
            if (path.startsWith("chests/underwater_ruin_")) {
                return List.of("Ocean Ruin");
            }
            if (path.startsWith("chests/ancient_city")) {
                return List.of("Ancient City");
            }
        }
        return List.of();
    }

    /**
     * Kicks off an asynchronous background scan of modded structure templates and syncs
     * the results to all online players once complete. Safe to call on server start and /reload.
     */
    public static void startScanAsync(MinecraftServer server) {
        int gen = scanGeneration.incrementAndGet();
        resolvedStructures = VANILLA_TABLE_STRUCTURES;

        if (!Config.scanModdedStructures) {
            LootTickets.LOGGER.debug("Loot Tickets: Modded structure scanning disabled by config; using vanilla map only.");
            ModNetworking.syncLootTableStructuresToAll(server);
            return;
        }

        ResourceManager resourceManager = server.getResourceManager();
        CompletableFuture.supplyAsync(() -> scanModdedStructures(resourceManager, gen), Util.backgroundExecutor())
            .thenAccept(result -> {
                if (result == null || scanGeneration.get() != gen || !server.isRunning()) {
                    return;
                }
                resolvedStructures = result;
                server.execute(() -> {
                    if (scanGeneration.get() == gen && server.isRunning()) {
                        ModNetworking.syncLootTableStructuresToAll(server);
                    }
                });
            })
            .exceptionally(ex -> {
                LootTickets.LOGGER.warn("Loot Tickets: Failed to scan modded structure templates", ex);
                return null;
            });
    }

    public static void clear() {
        scanGeneration.incrementAndGet();
        resolvedStructures = VANILLA_TABLE_STRUCTURES;
    }

    /**
     * Public package-accessible scan helper (also usable for offline testing).
     * Scans non-vanilla structures from the given ResourceManager and merges them with the vanilla map.
     */
    static Map<ResourceLocation, List<String>> scanModdedStructures(ResourceManager resourceManager, int expectedGen) {
        long startNanos = System.nanoTime();

        // 1. Discover non-vanilla (or custom datapack) structure definitions and their seed pools/templates
        Map<ResourceLocation, Set<ResourceLocation>> structureStartPools = new HashMap<>();
        Map<ResourceLocation, Set<ResourceLocation>> structureDirectTemplates = new HashMap<>();

        Map<ResourceLocation, Resource> structureResources = resourceManager.listResources(
            "worldgen/structure",
            loc -> loc.getPath().endsWith(".json")
        );

        for (Map.Entry<ResourceLocation, Resource> entry : structureResources.entrySet()) {
            if (isCancelled(expectedGen)) return null;

            ResourceLocation fileLoc = entry.getKey();
            String structurePath = stripPrefixAndSuffix(fileLoc.getPath(), "worldgen/structure/", ".json");
            if ("minecraft".equals(fileLoc.getNamespace()) && KNOWN_VANILLA_STRUCTURE_PATHS.contains(structurePath)) {
                continue;
            }

            ResourceLocation structureId = ResourceLocation.fromNamespaceAndPath(fileLoc.getNamespace(), structurePath);
            try (Reader reader = entry.getValue().openAsReader()) {
                JsonElement root = JsonParser.parseReader(reader);
                Set<ResourceLocation> pools = new HashSet<>();
                Set<ResourceLocation> templates = new HashSet<>();
                extractStructureReferences(root, pools, templates);
                if (!pools.isEmpty()) {
                    structureStartPools.put(structureId, pools);
                }
                if (!templates.isEmpty()) {
                    structureDirectTemplates.put(structureId, templates);
                }
            } catch (Exception ignored) {
            }
        }

        if (structureStartPools.isEmpty() && structureDirectTemplates.isEmpty()) {
            LootTickets.LOGGER.debug("Loot Tickets: No modded jigsaw/template structures to scan.");
            return VANILLA_TABLE_STRUCTURES;
        }

        // 2. Load template pool definitions (small JSON files) only when structures reference pools
        Map<ResourceLocation, PoolDefinition> poolDefinitions = new HashMap<>();
        if (!structureStartPools.isEmpty()) {
            Map<ResourceLocation, Resource> poolResources = resourceManager.listResources(
                "worldgen/template_pool",
                loc -> loc.getPath().endsWith(".json")
            );
            for (Map.Entry<ResourceLocation, Resource> entry : poolResources.entrySet()) {
                if (isCancelled(expectedGen)) return null;

                ResourceLocation fileLoc = entry.getKey();
                String poolPath = stripPrefixAndSuffix(fileLoc.getPath(), "worldgen/template_pool/", ".json");
                ResourceLocation poolId = ResourceLocation.fromNamespaceAndPath(fileLoc.getNamespace(), poolPath);
                try (Reader reader = entry.getValue().openAsReader()) {
                    JsonElement root = JsonParser.parseReader(reader);
                    poolDefinitions.put(poolId, parsePoolDefinition(root));
                } catch (Exception ignored) {
                }
            }
        }

        // 3. Lazy-cached streaming NBT template scan + processor list scan driven by BFS from each structure
        Map<ResourceLocation, TemplateScanResult> templateCache = new HashMap<>();
        Map<ResourceLocation, Set<ResourceLocation>> processorLootCache = new HashMap<>();
        Map<ResourceLocation, TreeSet<String>> discoveredByTable = new HashMap<>();

        Set<ResourceLocation> allStructures = new HashSet<>(structureStartPools.keySet());
        allStructures.addAll(structureDirectTemplates.keySet());

        for (ResourceLocation structureId : allStructures) {
            if (isCancelled(expectedGen)) return null;

            Set<ResourceLocation> visitedPools = new HashSet<>();
            Set<ResourceLocation> visitedTemplates = new HashSet<>();
            Queue<ResourceLocation> poolQueue = new ArrayDeque<>();
            Queue<ResourceLocation> templateQueue = new ArrayDeque<>();

            Set<ResourceLocation> seeds = structureStartPools.get(structureId);
            if (seeds != null) {
                for (ResourceLocation pool : seeds) {
                    if (visitedPools.add(pool)) {
                        poolQueue.add(pool);
                    }
                }
            }
            Set<ResourceLocation> directTemplates = structureDirectTemplates.get(structureId);
            if (directTemplates != null) {
                for (ResourceLocation tpl : directTemplates) {
                    if (visitedTemplates.add(tpl)) {
                        templateQueue.add(tpl);
                    }
                }
            }

            Set<ResourceLocation> structureLootTables = new HashSet<>();

            while (!poolQueue.isEmpty() || !templateQueue.isEmpty()) {
                if (isCancelled(expectedGen)) return null;

                while (!poolQueue.isEmpty()) {
                    ResourceLocation poolId = poolQueue.poll();
                    PoolDefinition pool = poolDefinitions.get(poolId);
                    if (pool == null) continue;

                    if (pool.fallbackPool != null && !EMPTY_POOL.equals(pool.fallbackPool) && visitedPools.add(pool.fallbackPool)) {
                        poolQueue.add(pool.fallbackPool);
                    }
                    structureLootTables.addAll(pool.inlineLootTables);

                    for (ResourceLocation procListId : pool.processorLists) {
                        Set<ResourceLocation> procLoots = processorLootCache.computeIfAbsent(
                            procListId,
                            id -> scanProcessorList(resourceManager, id)
                        );
                        structureLootTables.addAll(procLoots);
                    }

                    for (ResourceLocation tpl : pool.templates) {
                        if (visitedTemplates.add(tpl)) {
                            templateQueue.add(tpl);
                        }
                    }
                }

                while (!templateQueue.isEmpty()) {
                    if (isCancelled(expectedGen)) return null;

                    ResourceLocation templateId = templateQueue.poll();
                    TemplateScanResult scan = templateCache.computeIfAbsent(
                        templateId,
                        id -> scanTemplateNbt(resourceManager, id)
                    );
                    structureLootTables.addAll(scan.lootTables);

                    for (ResourceLocation childPool : scan.childPools) {
                        if (!EMPTY_POOL.equals(childPool) && visitedPools.add(childPool)) {
                            poolQueue.add(childPool);
                        }
                    }
                }
            }

            for (ResourceLocation lootTable : structureLootTables) {
                discoveredByTable
                    .computeIfAbsent(lootTable, k -> new TreeSet<>())
                    .add(structureId.toString());
            }
        }

        // 4. Merge curated vanilla entries + discovered modded structures cleanly
        Map<ResourceLocation, List<String>> merged = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, List<String>> vanillaEntry : VANILLA_TABLE_STRUCTURES.entrySet()) {
            LinkedHashSet<String> combined = new LinkedHashSet<>(vanillaEntry.getValue());
            TreeSet<String> modded = discoveredByTable.remove(vanillaEntry.getKey());
            if (modded != null) {
                combined.addAll(modded);
            }
            merged.put(vanillaEntry.getKey(), List.copyOf(combined));
        }

        for (Map.Entry<ResourceLocation, TreeSet<String>> moddedEntry : discoveredByTable.entrySet()) {
            LinkedHashSet<String> combined = new LinkedHashSet<>(getVanillaFallback(moddedEntry.getKey()));
            combined.addAll(moddedEntry.getValue());
            merged.put(moddedEntry.getKey(), List.copyOf(combined));
        }

        long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
        LootTickets.LOGGER.info(
            "Loot Tickets: Scanned {} modded structure templates across {} structures in {} ms ({} loot tables mapped).",
            templateCache.size(), allStructures.size(), elapsedMs, merged.size()
        );

        return Collections.unmodifiableMap(merged);
    }

    private static boolean isCancelled(int expectedGen) {
        return expectedGen >= 0 && scanGeneration.get() != expectedGen;
    }

    private static void extractStructureReferences(JsonElement element, Set<ResourceLocation> pools, Set<ResourceLocation> templates) {
        if (element == null || element.isJsonNull()) return;

        if (element.isJsonObject()) {
            JsonObject obj = element.getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                String key = entry.getKey();
                JsonElement val = entry.getValue();
                if (STRUCTURE_POOL_KEYS.contains(key)) {
                    collectResourceLocations(val, pools);
                } else if (STRUCTURE_TEMPLATE_KEYS.contains(key)) {
                    collectResourceLocations(val, templates);
                } else if (val.isJsonObject() || val.isJsonArray()) {
                    extractStructureReferences(val, pools, templates);
                }
            }
        } else if (element.isJsonArray()) {
            for (JsonElement item : element.getAsJsonArray()) {
                extractStructureReferences(item, pools, templates);
            }
        }
    }

    private static void collectResourceLocations(JsonElement element, Set<ResourceLocation> out) {
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
            ResourceLocation loc = ResourceLocation.tryParse(element.getAsString());
            if (loc != null && !EMPTY_POOL.equals(loc)) {
                out.add(loc);
            }
        } else if (element.isJsonArray()) {
            for (JsonElement child : element.getAsJsonArray()) {
                collectResourceLocations(child, out);
            }
        } else if (element.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
                collectResourceLocations(entry.getValue(), out);
            }
        }
    }

    private static PoolDefinition parsePoolDefinition(JsonElement root) {
        ResourceLocation fallback = null;
        Set<ResourceLocation> templates = new HashSet<>();
        Set<ResourceLocation> processorLists = new HashSet<>();
        Set<ResourceLocation> inlineLoots = new HashSet<>();

        if (root != null && root.isJsonObject()) {
            JsonObject obj = root.getAsJsonObject();
            if (obj.has("fallback") && obj.get("fallback").isJsonPrimitive()) {
                fallback = ResourceLocation.tryParse(obj.get("fallback").getAsString());
            }
            if (obj.has("elements") && obj.get("elements").isJsonArray()) {
                parsePoolElements(obj.getAsJsonArray("elements"), templates, processorLists, inlineLoots);
            }
        }

        return new PoolDefinition(fallback, templates, processorLists, inlineLoots);
    }

    private static void parsePoolElements(
        JsonArray elements,
        Set<ResourceLocation> templates,
        Set<ResourceLocation> processorLists,
        Set<ResourceLocation> inlineLoots
    ) {
        for (JsonElement wrapper : elements) {
            if (!wrapper.isJsonObject()) continue;
            JsonObject wrapperObj = wrapper.getAsJsonObject();
            JsonElement elem = wrapperObj.has("element") ? wrapperObj.get("element") : wrapperObj;
            if (!elem.isJsonObject()) continue;
            JsonObject elemObj = elem.getAsJsonObject();

            if (elemObj.has("location") && elemObj.get("location").isJsonPrimitive()) {
                ResourceLocation loc = ResourceLocation.tryParse(elemObj.get("location").getAsString());
                if (loc != null) {
                    templates.add(loc);
                }
            }
            if (elemObj.has("processors")) {
                JsonElement proc = elemObj.get("processors");
                if (proc.isJsonPrimitive() && proc.getAsJsonPrimitive().isString()) {
                    ResourceLocation procLoc = ResourceLocation.tryParse(proc.getAsString());
                    if (procLoc != null && !EMPTY_POOL.equals(procLoc)) {
                        processorLists.add(procLoc);
                    }
                } else {
                    extractLootTablesFromJson(proc, inlineLoots);
                }
            }
            // Handle minecraft:list_pool_element which nests child elements
            if (elemObj.has("elements") && elemObj.get("elements").isJsonArray()) {
                parsePoolElements(elemObj.getAsJsonArray("elements"), templates, processorLists, inlineLoots);
            }
        }
    }

    private static Set<ResourceLocation> scanProcessorList(ResourceManager resourceManager, ResourceLocation processorListId) {
        ResourceLocation fileLoc = ResourceLocation.fromNamespaceAndPath(
            processorListId.getNamespace(),
            "worldgen/processor_list/" + processorListId.getPath() + ".json"
        );
        Optional<Resource> res = resourceManager.getResource(fileLoc);
        if (res.isEmpty()) {
            return Set.of();
        }
        Set<ResourceLocation> found = new HashSet<>();
        try (Reader reader = res.get().openAsReader()) {
            extractLootTablesFromJson(JsonParser.parseReader(reader), found);
        } catch (Exception ignored) {
        }
        return found;
    }

    private static void extractLootTablesFromJson(JsonElement element, Set<ResourceLocation> out) {
        if (element == null || element.isJsonNull()) return;
        if (element.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
                String key = entry.getKey();
                JsonElement val = entry.getValue();
                if (("LootTable".equals(key) || "loot_table".equals(key))
                        && val.isJsonPrimitive() && val.getAsJsonPrimitive().isString()) {
                    ResourceLocation loc = ResourceLocation.tryParse(val.getAsString());
                    if (loc != null) {
                        out.add(loc);
                    }
                } else if (val.isJsonObject() || val.isJsonArray()) {
                    extractLootTablesFromJson(val, out);
                }
            }
        } else if (element.isJsonArray()) {
            for (JsonElement child : element.getAsJsonArray()) {
                extractLootTablesFromJson(child, out);
            }
        }
    }

    private static TemplateScanResult scanTemplateNbt(ResourceManager resourceManager, ResourceLocation templateId) {
        // Minecraft 1.21+ uses data/<ns>/structure/<path>.nbt; check legacy "structures/" as fallback
        ResourceLocation primaryLoc = ResourceLocation.fromNamespaceAndPath(
            templateId.getNamespace(),
            "structure/" + templateId.getPath() + ".nbt"
        );
        Optional<Resource> res = resourceManager.getResource(primaryLoc);
        if (res.isEmpty()) {
            ResourceLocation legacyLoc = ResourceLocation.fromNamespaceAndPath(
                templateId.getNamespace(),
                "structures/" + templateId.getPath() + ".nbt"
            );
            res = resourceManager.getResource(legacyLoc);
        }
        if (res.isEmpty()) {
            return TemplateScanResult.EMPTY;
        }

        try (InputStream stream = res.get().open()) {
            return parseTemplateStream(stream);
        } catch (Exception ignored) {
            return TemplateScanResult.EMPTY;
        }
    }

    /**
     * Streams a compressed Minecraft structure .nbt stream and extracts only LootTable references
     * and Jigsaw child pool references without constructing CompoundTags or BlockStates in memory.
     */
    public static TemplateScanResult parseTemplateStream(InputStream compressedStream) throws Exception {
        TemplateNbtVisitor visitor = new TemplateNbtVisitor();
        NbtIo.parseCompressed(compressedStream, visitor, NbtAccounter.unlimitedHeap());
        if (visitor.lootTables.isEmpty() && visitor.childPools.isEmpty()) {
            return TemplateScanResult.EMPTY;
        }
        return new TemplateScanResult(visitor.lootTables, visitor.childPools);
    }

    private static String stripPrefixAndSuffix(String value, String prefix, String suffix) {
        int start = value.startsWith(prefix) ? prefix.length() : 0;
        int end = value.endsWith(suffix) ? value.length() - suffix.length() : value.length();
        return value.substring(start, Math.max(start, end));
    }

    private static Map<ResourceLocation, List<String>> buildVanillaTableMap() {
        Map<ResourceLocation, List<String>> map = new LinkedHashMap<>();

        putVanilla(map, "chests/abandoned_mineshaft", "Mineshaft");
        putVanilla(map, "chests/ancient_city", "Ancient City");
        putVanilla(map, "chests/ancient_city_ice_box", "Ancient City");
        putVanilla(map, "chests/bastion_bridge", "Bastion Remnant");
        putVanilla(map, "chests/bastion_hoglin_stable", "Bastion Remnant");
        putVanilla(map, "chests/bastion_other", "Bastion Remnant");
        putVanilla(map, "chests/bastion_treasure", "Bastion Remnant");
        putVanilla(map, "chests/buried_treasure", "Buried Treasure");
        putVanilla(map, "chests/desert_pyramid", "Desert Pyramid");
        putVanilla(map, "chests/end_city_treasure", "End City");
        putVanilla(map, "chests/igloo_chest", "Igloo");
        putVanilla(map, "chests/jungle_temple", "Jungle Pyramid");
        putVanilla(map, "chests/jungle_temple_dispenser", "Jungle Pyramid");
        putVanilla(map, "chests/nether_bridge", "Nether Fortress");
        putVanilla(map, "chests/pillager_outpost", "Pillager Outpost");
        putVanilla(map, "chests/ruined_portal", "Ruined Portal");
        putVanilla(map, "chests/shipwreck_map", "Shipwreck");
        putVanilla(map, "chests/shipwreck_supply", "Shipwreck");
        putVanilla(map, "chests/shipwreck_treasure", "Shipwreck");
        putVanilla(map, "chests/simple_dungeon", "Monster Room");
        putVanilla(map, "chests/spawn_bonus_chest", "Bonus Chest");
        putVanilla(map, "chests/stronghold_corridor", "Stronghold");
        putVanilla(map, "chests/stronghold_crossing", "Stronghold");
        putVanilla(map, "chests/stronghold_library", "Stronghold");
        putVanilla(map, "chests/underwater_ruin_big", "Ocean Ruin");
        putVanilla(map, "chests/underwater_ruin_small", "Ocean Ruin");
        putVanilla(map, "chests/woodland_mansion", "Woodland Mansion");

        // Village chests
        putVanilla(map, "chests/village/village_desert_house", "Desert Village");
        putVanilla(map, "chests/village/village_plains_house", "Plains Village");
        putVanilla(map, "chests/village/village_savanna_house", "Savanna Village");
        putVanilla(map, "chests/village/village_snowy_house", "Snowy Village");
        putVanilla(map, "chests/village/village_taiga_house", "Taiga Village");
        putVanilla(map, "chests/village/village_armorer", "Village");
        putVanilla(map, "chests/village/village_butcher", "Village");
        putVanilla(map, "chests/village/village_cartographer", "Village");
        putVanilla(map, "chests/village/village_fisher", "Village");
        putVanilla(map, "chests/village/village_fletcher", "Village");
        putVanilla(map, "chests/village/village_mason", "Village");
        putVanilla(map, "chests/village/village_shepherd", "Village");
        putVanilla(map, "chests/village/village_tannery", "Village");
        putVanilla(map, "chests/village/village_temple", "Village");
        putVanilla(map, "chests/village/village_toolsmith", "Village");
        putVanilla(map, "chests/village/village_weaponsmith", "Village");

        // Trial Chambers chests
        putVanilla(map, "chests/trial_chambers/corridor", "Trial Chambers");
        putVanilla(map, "chests/trial_chambers/entrance", "Trial Chambers");
        putVanilla(map, "chests/trial_chambers/intersection", "Trial Chambers");
        putVanilla(map, "chests/trial_chambers/intersection_barrel", "Trial Chambers");
        putVanilla(map, "chests/trial_chambers/reward", "Trial Chambers");
        putVanilla(map, "chests/trial_chambers/reward_common", "Trial Chambers");
        putVanilla(map, "chests/trial_chambers/reward_ominous", "Trial Chambers");
        putVanilla(map, "chests/trial_chambers/reward_ominous_common", "Trial Chambers");
        putVanilla(map, "chests/trial_chambers/reward_ominous_rare", "Trial Chambers");
        putVanilla(map, "chests/trial_chambers/reward_ominous_unique", "Trial Chambers");
        putVanilla(map, "chests/trial_chambers/reward_rare", "Trial Chambers");
        putVanilla(map, "chests/trial_chambers/reward_unique", "Trial Chambers");
        putVanilla(map, "chests/trial_chambers/supply", "Trial Chambers");

        return Collections.unmodifiableMap(map);
    }

    private static void putVanilla(Map<ResourceLocation, List<String>> map, String path, String structureName) {
        map.put(ResourceLocation.withDefaultNamespace(path), List.of(structureName));
    }

    private record PoolDefinition(
        ResourceLocation fallbackPool,
        Set<ResourceLocation> templates,
        Set<ResourceLocation> processorLists,
        Set<ResourceLocation> inlineLootTables
    ) {}

    public record TemplateScanResult(Set<ResourceLocation> lootTables, Set<ResourceLocation> childPools) {
        public static final TemplateScanResult EMPTY = new TemplateScanResult(Set.of(), Set.of());
    }

    /**
     * Ultra-fast zero-tree-allocation streaming NBT visitor for Minecraft structure templates.
     * Skips palette, size, DataVersion, block pos/state, and all non-relevant NBT fields
     * at the binary stream level before allocating any strings or tags.
     */
    private static final class TemplateNbtVisitor implements SkipAll {
        private enum PendingField { NONE, LOOT_TABLE, POOL }

        final Set<ResourceLocation> lootTables = new HashSet<>();
        final Set<ResourceLocation> childPools = new HashSet<>();

        // Container nesting depth:
        // 1 = root compound
        // 2 = blocks / entities list
        // 3 = individual block / entity compound
        // >= 4 = block entity / entity "nbt" compound (and nested tags inside it)
        private int depth = 0;
        private PendingField pendingField = PendingField.NONE;

        @Override
        public ValueResult visitRootEntry(TagType<?> type) {
            if (type == CompoundTag.TYPE) {
                depth = 1;
                return ValueResult.CONTINUE;
            }
            return ValueResult.HALT;
        }

        @Override
        public EntryResult visitEntry(TagType<?> type) {
            if (depth == 1) {
                return type == ListTag.TYPE ? EntryResult.ENTER : EntryResult.SKIP;
            }
            if (depth == 3) {
                return type == CompoundTag.TYPE ? EntryResult.ENTER : EntryResult.SKIP;
            }
            if (depth >= 4) {
                return (type == StringTag.TYPE || type == CompoundTag.TYPE || type == ListTag.TYPE)
                    ? EntryResult.ENTER
                    : EntryResult.SKIP;
            }
            return EntryResult.SKIP;
        }

        @Override
        public EntryResult visitEntry(TagType<?> type, String id) {
            if (depth == 1) {
                if ("blocks".equals(id) || "entities".equals(id)) {
                    depth++;
                    return EntryResult.ENTER;
                }
                return EntryResult.SKIP;
            }
            if (depth == 3) {
                if ("nbt".equals(id)) {
                    depth++;
                    return EntryResult.ENTER;
                }
                return EntryResult.SKIP;
            }
            if (depth >= 4) {
                if (type == StringTag.TYPE) {
                    if ("LootTable".equals(id) || "loot_table".equals(id)) {
                        pendingField = PendingField.LOOT_TABLE;
                        return EntryResult.ENTER;
                    }
                    if ("pool".equals(id)) {
                        pendingField = PendingField.POOL;
                        return EntryResult.ENTER;
                    }
                    return EntryResult.SKIP;
                }
                if (type == CompoundTag.TYPE || type == ListTag.TYPE) {
                    depth++;
                    return EntryResult.ENTER;
                }
            }
            return EntryResult.SKIP;
        }

        @Override
        public ValueResult visitList(TagType<?> elementType, int size) {
            if (size <= 0) {
                return ValueResult.BREAK;
            }
            if (depth == 2 && elementType != CompoundTag.TYPE) {
                return ValueResult.BREAK;
            }
            if (depth >= 4 && elementType != CompoundTag.TYPE && elementType != ListTag.TYPE) {
                return ValueResult.BREAK;
            }
            return ValueResult.CONTINUE;
        }

        @Override
        public EntryResult visitElement(TagType<?> type, int index) {
            if (depth == 2 && type == CompoundTag.TYPE) {
                depth++;
                return EntryResult.ENTER;
            }
            if (depth >= 4 && (type == CompoundTag.TYPE || type == ListTag.TYPE)) {
                depth++;
                return EntryResult.ENTER;
            }
            return EntryResult.SKIP;
        }

        @Override
        public ValueResult visit(String value) {
            if (pendingField == PendingField.LOOT_TABLE) {
                ResourceLocation loc = ResourceLocation.tryParse(value);
                if (loc != null) {
                    lootTables.add(loc);
                }
            } else if (pendingField == PendingField.POOL) {
                ResourceLocation loc = ResourceLocation.tryParse(value);
                if (loc != null && !EMPTY_POOL.equals(loc)) {
                    childPools.add(loc);
                }
            }
            pendingField = PendingField.NONE;
            return ValueResult.CONTINUE;
        }

        @Override
        public ValueResult visitContainerEnd() {
            if (depth > 0) {
                depth--;
            }
            pendingField = PendingField.NONE;
            return ValueResult.CONTINUE;
        }
    }
}
