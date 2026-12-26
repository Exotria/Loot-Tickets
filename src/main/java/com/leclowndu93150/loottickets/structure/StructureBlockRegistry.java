package com.leclowndu93150.loottickets.structure;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.util.LootTableStructureResolver;
import net.minecraft.Util;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import org.jetbrains.annotations.Nullable;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Collects weighted building-block palettes per structure for Structure Block Redemption.
 *
 * - Hardcoded Java-built vanilla structures (stronghold, mineshaft, nether fortress, desert/jungle
 *   pyramids, swamp hut, ocean monument, buried treasure, nether fossil) use curated weighted lists.
 * - NBT / jigsaw structures (villages, bastions, end cities, ancient cities, trail ruins, trial
 *   chambers, pillager outposts, shipwrecks, igloos, ruined portals, ocean ruins, woodland mansions,
 *   AND modded jigsaw structures) have their actual placed block counts tallied asynchronously from
 *   {@code data/<ns>/structure/**\/*.nbt} templates at server startup.
 * - Air, structure voids, jigsaw/command/unobtainable blocks, containers, spawners, liquids, and
 *   configured high-value treasure blocks (gold/diamond/emerald/netherite blocks, etc.) are filtered out.
 */
public final class StructureBlockRegistry {

    private static final Map<ResourceLocation, Map<Block, Integer>> CURATED = buildCuratedPalettes();
    private static volatile Map<ResourceLocation, Map<Block, Integer>> scanned = new ConcurrentHashMap<>();

    private static final Set<Block> HARD_EXCLUDED = Set.of(
        Blocks.AIR, Blocks.CAVE_AIR, Blocks.VOID_AIR,
        Blocks.STRUCTURE_BLOCK, Blocks.STRUCTURE_VOID, Blocks.JIGSAW,
        Blocks.BARRIER, Blocks.LIGHT, Blocks.BEDROCK, Blocks.REINFORCED_DEEPSLATE,
        Blocks.COMMAND_BLOCK, Blocks.CHAIN_COMMAND_BLOCK, Blocks.REPEATING_COMMAND_BLOCK,
        Blocks.END_PORTAL, Blocks.END_PORTAL_FRAME, Blocks.END_GATEWAY, Blocks.NETHER_PORTAL,
        Blocks.WATER, Blocks.LAVA, Blocks.FIRE, Blocks.SOUL_FIRE,
        Blocks.SPAWNER, Blocks.TRIAL_SPAWNER, Blocks.VAULT, Blocks.INFESTED_STONE,
        Blocks.INFESTED_COBBLESTONE, Blocks.INFESTED_STONE_BRICKS, Blocks.INFESTED_MOSSY_STONE_BRICKS,
        Blocks.INFESTED_CRACKED_STONE_BRICKS, Blocks.INFESTED_CHISELED_STONE_BRICKS,
        Blocks.INFESTED_DEEPSLATE, Blocks.BUDDING_AMETHYST, Blocks.DRAGON_EGG, Blocks.BEACON,
        Blocks.FARMLAND, Blocks.DIRT_PATH, Blocks.FROSTED_ICE, Blocks.POWDER_SNOW,
        Blocks.SUSPICIOUS_SAND, Blocks.SUSPICIOUS_GRAVEL
    );

    private static final Map<ResourceLocation, ResourceLocation> VANILLA_CHEST_TO_STRUCTURE = buildVanillaChestToStructure();

    private StructureBlockRegistry() {}

    public static void startScanAsync(MinecraftServer server) {
        ResourceManager rm = server.getResourceManager();
        CompletableFuture.runAsync(() -> {
            Map<ResourceLocation, Map<Block, Integer>> result = new HashMap<>();
            try {
                Map<ResourceLocation, Resource> templates = rm.listResources("structure", rl -> rl.getPath().endsWith(".nbt"));
                for (Map.Entry<ResourceLocation, Resource> entry : templates.entrySet()) {
                    ResourceLocation resId = entry.getKey();
                    ResourceLocation structId = mapTemplatePathToStructureId(resId);
                    if (structId == null) {
                        continue;
                    }
                    try (InputStream in = entry.getValue().open()) {
                        CompoundTag root = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
                        tallyTemplate(root, result.computeIfAbsent(structId, k -> new HashMap<>()));
                    } catch (Exception ignored) {
                    }
                }
            } catch (Exception e) {
                LootTickets.LOGGER.debug("Structure block scan encountered error: {}", e.getMessage());
            }
            scanned = result;
            LootTickets.LOGGER.info("StructureBlockRegistry indexed weighted block palettes for {} NBT structures", result.size());
        }, Util.backgroundExecutor());
    }

    public static void clear() {
        scanned = new ConcurrentHashMap<>();
    }

    /**
     * Resolves a chest loot table (e.g. {@code minecraft:chests/end_city_treasure}) to its structure ID,
     * returning {@code null} if this loot table is not tied to a redeemable structure.
     */
    @Nullable
    public static ResourceLocation resolveStructureForLootTable(ResourceLocation lootTableId) {
        if (lootTableId == null || !lootTableId.getPath().startsWith("chests/")) {
            return null;
        }
        ResourceLocation curatedHit = VANILLA_CHEST_TO_STRUCTURE.get(lootTableId);
        if (curatedHit != null) {
            return curatedHit;
        }
        // Fallback to LootTableStructureResolver for modded structures
        Map<ResourceLocation, List<String>> resolved = LootTableStructureResolver.getResolvedStructures();
        List<String> names = resolved.get(lootTableId);
        if (names != null && !names.isEmpty()) {
            // Try matching scanned structures by namespace + formatted/raw path
            String ns = lootTableId.getNamespace();
            for (ResourceLocation candidate : scanned.keySet()) {
                if (candidate.getNamespace().equals(ns)) {
                    String pretty = LootTableStructureResolver.formatStructureName(candidate);
                    if (names.contains(pretty) || names.contains(candidate.toString())) {
                        return candidate;
                    }
                }
            }
            // Also check all namespaces
            for (ResourceLocation candidate : scanned.keySet()) {
                String pretty = LootTableStructureResolver.formatStructureName(candidate);
                if (names.contains(pretty)) {
                    return candidate;
                }
            }
        }
        return null;
    }

    public static boolean hasPalette(ResourceLocation structureId) {
        if (structureId == null) {
            return false;
        }
        Map<Block, Integer> p = getFilteredPalette(structureId);
        return !p.isEmpty();
    }

    /**
     * Rolls a grab bag of building blocks from {@code structureId}, weighting both which blocks
     * appear AND each block's stack size proportionally to its actual frequency in the structure.
     */
    public static List<ItemStack> rollBlocks(ResourceLocation structureId, RandomSource random, int targetTotalBlocks) {
        Map<Block, Integer> palette = getFilteredPalette(structureId);
        if (palette.isEmpty()) {
            return List.of();
        }
        long totalWeight = 0L;
        List<Map.Entry<Block, Integer>> entries = new ArrayList<>(palette.entrySet());
        for (Map.Entry<Block, Integer> e : entries) {
            totalWeight += e.getValue();
        }
        if (totalWeight <= 0L) {
            return List.of();
        }

        // Roll 4 weighted draws (merged by item) where each draw's count scales gently with rarity
        Map<Item, Integer> bag = new LinkedHashMap<>();
        int remaining = Math.max(8, targetTotalBlocks);
        int picks = Math.min(4, Math.max(1, entries.size()));
        for (int p = 0; p < picks && remaining > 0; p++) {
            Map.Entry<Block, Integer> picked = pickWeighted(entries, totalWeight, random);
            if (picked == null) {
                break;
            }
            Item item = picked.getKey().asItem();
            if (item == Items.AIR) {
                continue;
            }
            double share = (double) picked.getValue() / (double) totalWeight;
            int chunkSize;
            if (p == picks - 1) {
                chunkSize = remaining;
            } else {
                // Common blocks yield larger stacks; rare accent blocks yield smaller stacks
                int base = Math.max(4, (int) Math.round(targetTotalBlocks * Math.max(0.12, Math.min(0.45, share * 1.6))));
                chunkSize = Math.min(remaining, Math.max(2, base + random.nextInt(5) - 2));
            }
            bag.merge(item, chunkSize, Integer::sum);
            remaining -= chunkSize;
        }

        List<ItemStack> stacks = new ArrayList<>();
        for (Map.Entry<Item, Integer> e : bag.entrySet()) {
            int count = e.getValue();
            int maxStack = e.getKey().getDefaultMaxStackSize();
            while (count > 0) {
                int take = Math.min(count, maxStack);
                stacks.add(new ItemStack(e.getKey(), take));
                count -= take;
            }
        }
        return stacks;
    }

    private static Map<Block, Integer> getFilteredPalette(ResourceLocation structureId) {
        Map<Block, Integer> raw = scanned.get(structureId);
        if (raw == null || raw.isEmpty()) {
            raw = CURATED.get(structureId);
        }
        if (raw == null || raw.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Block, Integer> filtered = new LinkedHashMap<>();
        for (Map.Entry<Block, Integer> e : raw.entrySet()) {
            if (e.getValue() > 0 && isAllowedBlock(e.getKey())) {
                filtered.put(e.getKey(), e.getValue());
            }
        }
        return filtered;
    }

    private static boolean isAllowedBlock(Block block) {
        if (block == null || HARD_EXCLUDED.contains(block)) {
            return false;
        }
        if (block instanceof EntityBlock) {
            return false;
        }
        Item item = block.asItem();
        if (item == Items.AIR) {
            return false;
        }
        ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(block);
        return !Config.isStructureBlockBlacklisted(blockId);
    }

    @Nullable
    private static Map.Entry<Block, Integer> pickWeighted(
        List<Map.Entry<Block, Integer>> entries,
        long totalWeight,
        RandomSource random
    ) {
        long roll = (long) (random.nextDouble() * totalWeight);
        long acc = 0L;
        for (Map.Entry<Block, Integer> e : entries) {
            acc += e.getValue();
            if (roll < acc) {
                return e;
            }
        }
        return entries.isEmpty() ? null : entries.get(entries.size() - 1);
    }

    private static void tallyTemplate(CompoundTag root, Map<Block, Integer> counts) {
        ListTag palette = root.getList("palette", Tag.TAG_COMPOUND);
        if (palette.isEmpty()) {
            ListTag palettes = root.getList("palettes", Tag.TAG_LIST);
            if (!palettes.isEmpty()) {
                palette = palettes.getList(0);
            }
        }
        if (palette.isEmpty()) {
            return;
        }
        Block[] indexToBlock = new Block[palette.size()];
        for (int i = 0; i < palette.size(); i++) {
            CompoundTag entry = palette.getCompound(i);
            ResourceLocation id = ResourceLocation.tryParse(entry.getString("Name"));
            if (id != null) {
                Block block = BuiltInRegistries.BLOCK.getOptional(id).orElse(Blocks.AIR);
                if (isAllowedBlock(block)) {
                    indexToBlock[i] = block;
                }
            }
        }
        ListTag blocks = root.getList("blocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < blocks.size(); i++) {
            int stateIdx = blocks.getCompound(i).getInt("state");
            if (stateIdx >= 0 && stateIdx < indexToBlock.length) {
                Block b = indexToBlock[stateIdx];
                if (b != null) {
                    counts.merge(b, 1, Integer::sum);
                }
            }
        }
    }

    @Nullable
    private static ResourceLocation mapTemplatePathToStructureId(ResourceLocation resId) {
        // resId path looks like "structure/<folder>/<...>.nbt"
        String path = resId.getPath();
        if (!path.startsWith("structure/") || !path.endsWith(".nbt")) {
            return null;
        }
        String rel = path.substring("structure/".length(), path.length() - ".nbt".length());
        String[] parts = rel.split("/");
        if (parts.length == 0) {
            return null;
        }
        String ns = resId.getNamespace();
        String top = parts[0];
        if ("minecraft".equals(ns)) {
            return switch (top) {
                case "village" -> parts.length >= 2
                    ? ResourceLocation.withDefaultNamespace("village_" + parts[1])
                    : ResourceLocation.withDefaultNamespace("village_plains");
                case "bastion" -> ResourceLocation.withDefaultNamespace("bastion_remnant");
                case "end_city" -> ResourceLocation.withDefaultNamespace("end_city");
                case "ancient_city" -> ResourceLocation.withDefaultNamespace("ancient_city");
                case "pillager_outpost" -> ResourceLocation.withDefaultNamespace("pillager_outpost");
                case "trail_ruins" -> ResourceLocation.withDefaultNamespace("trail_ruins");
                case "trial_chambers" -> ResourceLocation.withDefaultNamespace("trial_chambers");
                case "shipwreck" -> ResourceLocation.withDefaultNamespace("shipwreck");
                case "igloo" -> ResourceLocation.withDefaultNamespace("igloo");
                case "ruined_portal" -> ResourceLocation.withDefaultNamespace("ruined_portal");
                case "underwater_ruin" -> ResourceLocation.withDefaultNamespace(
                    rel.contains("warm") ? "ocean_ruin_warm" : "ocean_ruin_cold"
                );
                case "woodland_mansion" -> ResourceLocation.withDefaultNamespace("mansion");
                case "nether_fossils" -> ResourceLocation.withDefaultNamespace("nether_fossil");
                default -> null;
            };
        }
        // Modded structure folder maps cleanly to <namespace>:<top_folder>
        return ResourceLocation.fromNamespaceAndPath(ns, top);
    }

    private static Map<ResourceLocation, ResourceLocation> buildVanillaChestToStructure() {
        Map<ResourceLocation, ResourceLocation> m = new HashMap<>();
        m.put(ResourceLocation.withDefaultNamespace("chests/abandoned_mineshaft"), ResourceLocation.withDefaultNamespace("mineshaft"));
        m.put(ResourceLocation.withDefaultNamespace("chests/ancient_city"), ResourceLocation.withDefaultNamespace("ancient_city"));
        m.put(ResourceLocation.withDefaultNamespace("chests/ancient_city_ice_box"), ResourceLocation.withDefaultNamespace("ancient_city"));
        m.put(ResourceLocation.withDefaultNamespace("chests/bastion_bridge"), ResourceLocation.withDefaultNamespace("bastion_remnant"));
        m.put(ResourceLocation.withDefaultNamespace("chests/bastion_hoglin_stable"), ResourceLocation.withDefaultNamespace("bastion_remnant"));
        m.put(ResourceLocation.withDefaultNamespace("chests/bastion_other"), ResourceLocation.withDefaultNamespace("bastion_remnant"));
        m.put(ResourceLocation.withDefaultNamespace("chests/bastion_treasure"), ResourceLocation.withDefaultNamespace("bastion_remnant"));
        m.put(ResourceLocation.withDefaultNamespace("chests/buried_treasure"), ResourceLocation.withDefaultNamespace("buried_treasure"));
        m.put(ResourceLocation.withDefaultNamespace("chests/desert_pyramid"), ResourceLocation.withDefaultNamespace("desert_pyramid"));
        m.put(ResourceLocation.withDefaultNamespace("chests/end_city_treasure"), ResourceLocation.withDefaultNamespace("end_city"));
        m.put(ResourceLocation.withDefaultNamespace("chests/igloo_chest"), ResourceLocation.withDefaultNamespace("igloo"));
        m.put(ResourceLocation.withDefaultNamespace("chests/jungle_temple"), ResourceLocation.withDefaultNamespace("jungle_pyramid"));
        m.put(ResourceLocation.withDefaultNamespace("chests/jungle_temple_dispenser"), ResourceLocation.withDefaultNamespace("jungle_pyramid"));
        m.put(ResourceLocation.withDefaultNamespace("chests/nether_bridge"), ResourceLocation.withDefaultNamespace("fortress"));
        m.put(ResourceLocation.withDefaultNamespace("chests/pillager_outpost"), ResourceLocation.withDefaultNamespace("pillager_outpost"));
        m.put(ResourceLocation.withDefaultNamespace("chests/ruined_portal"), ResourceLocation.withDefaultNamespace("ruined_portal"));
        m.put(ResourceLocation.withDefaultNamespace("chests/shipwreck_map"), ResourceLocation.withDefaultNamespace("shipwreck"));
        m.put(ResourceLocation.withDefaultNamespace("chests/shipwreck_supply"), ResourceLocation.withDefaultNamespace("shipwreck"));
        m.put(ResourceLocation.withDefaultNamespace("chests/shipwreck_treasure"), ResourceLocation.withDefaultNamespace("shipwreck"));
        m.put(ResourceLocation.withDefaultNamespace("chests/simple_dungeon"), ResourceLocation.withDefaultNamespace("monster_room"));
        m.put(ResourceLocation.withDefaultNamespace("chests/stronghold_corridor"), ResourceLocation.withDefaultNamespace("stronghold"));
        m.put(ResourceLocation.withDefaultNamespace("chests/stronghold_crossing"), ResourceLocation.withDefaultNamespace("stronghold"));
        m.put(ResourceLocation.withDefaultNamespace("chests/stronghold_library"), ResourceLocation.withDefaultNamespace("stronghold"));
        m.put(ResourceLocation.withDefaultNamespace("chests/underwater_ruin_big"), ResourceLocation.withDefaultNamespace("ocean_ruin_cold"));
        m.put(ResourceLocation.withDefaultNamespace("chests/underwater_ruin_small"), ResourceLocation.withDefaultNamespace("ocean_ruin_warm"));
        m.put(ResourceLocation.withDefaultNamespace("chests/woodland_mansion"), ResourceLocation.withDefaultNamespace("mansion"));
        m.put(ResourceLocation.withDefaultNamespace("chests/village/village_desert_house"), ResourceLocation.withDefaultNamespace("village_desert"));
        m.put(ResourceLocation.withDefaultNamespace("chests/village/village_plains_house"), ResourceLocation.withDefaultNamespace("village_plains"));
        m.put(ResourceLocation.withDefaultNamespace("chests/village/village_savanna_house"), ResourceLocation.withDefaultNamespace("village_savanna"));
        m.put(ResourceLocation.withDefaultNamespace("chests/village/village_snowy_house"), ResourceLocation.withDefaultNamespace("village_snowy"));
        m.put(ResourceLocation.withDefaultNamespace("chests/village/village_taiga_house"), ResourceLocation.withDefaultNamespace("village_taiga"));
        m.put(ResourceLocation.withDefaultNamespace("chests/village/village_armorer"), ResourceLocation.withDefaultNamespace("village_plains"));
        m.put(ResourceLocation.withDefaultNamespace("chests/village/village_butcher"), ResourceLocation.withDefaultNamespace("village_plains"));
        m.put(ResourceLocation.withDefaultNamespace("chests/village/village_cartographer"), ResourceLocation.withDefaultNamespace("village_plains"));
        m.put(ResourceLocation.withDefaultNamespace("chests/village/village_fisher"), ResourceLocation.withDefaultNamespace("village_plains"));
        m.put(ResourceLocation.withDefaultNamespace("chests/village/village_fletcher"), ResourceLocation.withDefaultNamespace("village_plains"));
        m.put(ResourceLocation.withDefaultNamespace("chests/village/village_mason"), ResourceLocation.withDefaultNamespace("village_plains"));
        m.put(ResourceLocation.withDefaultNamespace("chests/village/village_shepherd"), ResourceLocation.withDefaultNamespace("village_plains"));
        m.put(ResourceLocation.withDefaultNamespace("chests/village/village_tannery"), ResourceLocation.withDefaultNamespace("village_plains"));
        m.put(ResourceLocation.withDefaultNamespace("chests/village/village_temple"), ResourceLocation.withDefaultNamespace("village_plains"));
        m.put(ResourceLocation.withDefaultNamespace("chests/village/village_toolsmith"), ResourceLocation.withDefaultNamespace("village_plains"));
        m.put(ResourceLocation.withDefaultNamespace("chests/village/village_weaponsmith"), ResourceLocation.withDefaultNamespace("village_plains"));
        m.put(ResourceLocation.withDefaultNamespace("chests/trial_chambers/corridor"), ResourceLocation.withDefaultNamespace("trial_chambers"));
        m.put(ResourceLocation.withDefaultNamespace("chests/trial_chambers/entrance"), ResourceLocation.withDefaultNamespace("trial_chambers"));
        m.put(ResourceLocation.withDefaultNamespace("chests/trial_chambers/intersection"), ResourceLocation.withDefaultNamespace("trial_chambers"));
        m.put(ResourceLocation.withDefaultNamespace("chests/trial_chambers/intersection_barrel"), ResourceLocation.withDefaultNamespace("trial_chambers"));
        m.put(ResourceLocation.withDefaultNamespace("chests/trial_chambers/reward"), ResourceLocation.withDefaultNamespace("trial_chambers"));
        m.put(ResourceLocation.withDefaultNamespace("chests/trial_chambers/reward_common"), ResourceLocation.withDefaultNamespace("trial_chambers"));
        m.put(ResourceLocation.withDefaultNamespace("chests/trial_chambers/reward_ominous"), ResourceLocation.withDefaultNamespace("trial_chambers"));
        m.put(ResourceLocation.withDefaultNamespace("chests/trial_chambers/reward_ominous_common"), ResourceLocation.withDefaultNamespace("trial_chambers"));
        m.put(ResourceLocation.withDefaultNamespace("chests/trial_chambers/reward_ominous_rare"), ResourceLocation.withDefaultNamespace("trial_chambers"));
        m.put(ResourceLocation.withDefaultNamespace("chests/trial_chambers/reward_ominous_unique"), ResourceLocation.withDefaultNamespace("trial_chambers"));
        m.put(ResourceLocation.withDefaultNamespace("chests/trial_chambers/reward_rare"), ResourceLocation.withDefaultNamespace("trial_chambers"));
        m.put(ResourceLocation.withDefaultNamespace("chests/trial_chambers/reward_unique"), ResourceLocation.withDefaultNamespace("trial_chambers"));
        m.put(ResourceLocation.withDefaultNamespace("chests/trial_chambers/supply"), ResourceLocation.withDefaultNamespace("trial_chambers"));
        return m;
    }

    private static Map<ResourceLocation, Map<Block, Integer>> buildCuratedPalettes() {
        Map<ResourceLocation, Map<Block, Integer>> m = new HashMap<>();

        m.put(ResourceLocation.withDefaultNamespace("stronghold"), Map.of(
            Blocks.STONE_BRICKS, 55,
            Blocks.MOSSY_STONE_BRICKS, 18,
            Blocks.CRACKED_STONE_BRICKS, 14,
            Blocks.IRON_BARS, 6,
            Blocks.OAK_PLANKS, 5,
            Blocks.BOOKSHELF, 4,
            Blocks.STONE_BRICK_STAIRS, 6,
            Blocks.SMOOTH_STONE_SLAB, 4
        ));

        m.put(ResourceLocation.withDefaultNamespace("mineshaft"), Map.of(
            Blocks.OAK_PLANKS, 46,
            Blocks.OAK_FENCE, 24,
            Blocks.RAIL, 18,
            Blocks.COBWEB, 8,
            Blocks.CHAIN, 6,
            Blocks.TORCH, 5
        ));

        m.put(ResourceLocation.withDefaultNamespace("mineshaft_mesa"), Map.of(
            Blocks.DARK_OAK_PLANKS, 46,
            Blocks.DARK_OAK_FENCE, 24,
            Blocks.RAIL, 18,
            Blocks.COBWEB, 8,
            Blocks.CHAIN, 6,
            Blocks.TORCH, 5
        ));

        m.put(ResourceLocation.withDefaultNamespace("fortress"), Map.of(
            Blocks.NETHER_BRICKS, 70,
            Blocks.NETHER_BRICK_FENCE, 16,
            Blocks.NETHER_BRICK_STAIRS, 10,
            Blocks.SOUL_SAND, 4
        ));

        m.put(ResourceLocation.withDefaultNamespace("desert_pyramid"), Map.of(
            Blocks.SANDSTONE, 56,
            Blocks.CUT_SANDSTONE, 18,
            Blocks.CHISELED_SANDSTONE, 8,
            Blocks.SANDSTONE_STAIRS, 10,
            Blocks.ORANGE_TERRACOTTA, 10,
            Blocks.BLUE_TERRACOTTA, 3
        ));

        m.put(ResourceLocation.withDefaultNamespace("jungle_pyramid"), Map.of(
            Blocks.COBBLESTONE, 44,
            Blocks.MOSSY_COBBLESTONE, 42,
            Blocks.CHISELED_STONE_BRICKS, 8,
            Blocks.COBBLESTONE_STAIRS, 8,
            Blocks.VINE, 6
        ));

        m.put(ResourceLocation.withDefaultNamespace("swamp_hut"), Map.of(
            Blocks.SPRUCE_PLANKS, 50,
            Blocks.OAK_LOG, 22,
            Blocks.SPRUCE_STAIRS, 14,
            Blocks.OAK_FENCE, 8,
            Blocks.CAULDRON, 2
        ));

        m.put(ResourceLocation.withDefaultNamespace("monument"), Map.of(
            Blocks.PRISMARINE, 48,
            Blocks.PRISMARINE_BRICKS, 34,
            Blocks.DARK_PRISMARINE, 16,
            Blocks.SEA_LANTERN, 8
        ));

        m.put(ResourceLocation.withDefaultNamespace("buried_treasure"), Map.of(
            Blocks.SAND, 55,
            Blocks.SANDSTONE, 25,
            Blocks.GRAVEL, 12,
            Blocks.OAK_PLANKS, 8
        ));

        m.put(ResourceLocation.withDefaultNamespace("nether_fossil"), Map.of(
            Blocks.BONE_BLOCK, 100
        ));

        m.put(ResourceLocation.withDefaultNamespace("monster_room"), Map.of(
            Blocks.COBBLESTONE, 55,
            Blocks.MOSSY_COBBLESTONE, 45
        ));

        return m;
    }
}
