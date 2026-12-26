package com.leclowndu93150.loottickets;

import com.leclowndu93150.loottickets.network.ModNetworking;
import com.leclowndu93150.loottickets.prize.PrizeTrade;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@EventBusSubscriber(modid = LootTickets.MODID, bus = EventBusSubscriber.Bus.MOD)
public class Config {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    private static final ModConfigSpec.ConfigValue<List<? extends String>> REDEMPTION_BLACKLIST = BUILDER
        .comment("Loot tables that cannot be redeemed in the Redemption Center.",
                 "Explorer/treasure map tables (like shipwreck_map) now redeem safely as lazy Uncharted Maps.")
        .defineListAllowEmpty("redemption.blacklist",
            List.of(),
            Config::validateLootTableString
        );

    private static final ModConfigSpec.BooleanValue ENABLE_SPAWNER_TICKETS = BUILDER
        .comment("Drop mob-specific Spawner Tickets when breaking standard mob spawners (non-Silk Touch, non-Creative)")
        .define("spawners.enabled", true);

    private static final ModConfigSpec.BooleanValue ENABLE_SPAWNER_CRAFTING = BUILDER
        .comment("Allow trading matching Spawner Tickets of any specific mob for a placeable Monster Spawner of that mob in the Prizes tab")
        .define("spawners.craftableSpawners", true);

    private static final ModConfigSpec.IntValue SPAWNER_TRADE_COST = BUILDER
        .comment("Number of matching Spawner Tickets required to trade for that mob's placeable Monster Spawner")
        .defineInRange("spawners.spawnerTradeCost", 4, 1, 64);

    private static final ModConfigSpec.BooleanValue ENABLE_PRIZE_TRADES = BUILDER
        .comment("Enable prize trades and modular upgrades in the Prize Counter")
        .define("prizes.enabled", true);

    private static final List<String> DEFAULT_PRIZE_TRADES = List.of(
        "minecraft:emerald:4|minecraft:chests/*:2",
        "loottickets:ticket_bag:1|minecraft:chests/*:6",
        "enchanted_book:loottickets:ticket_extraction:1|minecraft:chests/*:12",
        "enchanted_book:loottickets:mob_ticket_extraction:1|minecraft:entities/*:8,item:minecraft:book:1",
        "loottickets:endless_glowberry_torch:1|spawner:minecraft:skeleton:3,item:minecraft:glow_berries:1",
        "loottickets:glow_marker:1|spawner:minecraft:silverfish:1,item:loottickets:endless_glowberry_torch:1",
        "loottickets:endless_mystery_meat:1|spawner:minecraft:zombie:4,item:minecraft:lava_bucket:1",
        "loottickets:chilled_sunglasses:1|spawner:minecraft:blaze:1,item:minecraft:blue_ice:16",
        "loottickets:webshaft_weaver:1|spawner:minecraft:cave_spider:3,item:minecraft:diamond_pickaxe:1",
        "loottickets:silkline_slinger:1|spawner:minecraft:spider:3,item:minecraft:fishing_rod:1",
        "loottickets:enchantment_crucible:1|spawner:minecraft:magma_cube:1,item:minecraft:nether_star:1,item:minecraft:netherite_ingot:1",
        "sunglasses_upgrade:loottickets:blindness_immunity|item:loottickets:chilled_sunglasses:1,minecraft:chests/ancient_city*:1,item:minecraft:nether_star:1",
        "sunglasses_upgrade:loottickets:clear_underwater|item:loottickets:chilled_sunglasses:1,minecraft:chests/shipwreck_*:1,item:minecraft:slime_block:1",
        "sunglasses_upgrade:loottickets:clear_lava|item:loottickets:chilled_sunglasses:1,minecraft:chests/bastion_*:1,item:minecraft:magma_cream:1",
        "sunglasses_upgrade:loottickets:mob_outlines|item:loottickets:chilled_sunglasses:1,minecraft:entities/warden:1,item:minecraft:amethyst_shard:1",
        "sunglasses_upgrade:loottickets:chest_vision|item:loottickets:chilled_sunglasses:1,minecraft:chests/simple_dungeon:4,item:minecraft:ender_eye:4",
        "sunglasses_upgrade:loottickets:trail_vision|item:loottickets:chilled_sunglasses:1,minecraft:chests/abandoned_mineshaft:3,item:minecraft:glow_ink_sac:4",
        "sunglasses_upgrade:loottickets:structure_sight|item:loottickets:chilled_sunglasses:1,minecraft:chests/end_city_treasure:2,item:loottickets:glimmering_compass:1,item:minecraft:nether_star:1",
        "sunglasses_upgrade:loottickets:goggles_of_revealing|item:loottickets:chilled_sunglasses:1,item:thaumaturge:goggles_revealing:1",
        "wand_upgrade:loottickets:brush_power|item:loottickets:ticket_extractor:1,minecraft:chests/*:4,item:minecraft:brush:1",
        "wand_upgrade:loottickets:glowberry_torch|item:loottickets:ticket_extractor:1,item:loottickets:endless_glowberry_torch:1",
        "wand_upgrade:loottickets:glow_marker|item:loottickets:ticket_extractor:1,item:loottickets:glow_marker:1",
        "wand_upgrade:loottickets:trail_flags|item:loottickets:ticket_extractor:1,minecraft:chests/abandoned_mineshaft:3,item:minecraft:torch:16",
        "wand_upgrade:loottickets:webshaft_weaver|item:loottickets:ticket_extractor:1,item:loottickets:webshaft_weaver:1",
        "wand_upgrade:loottickets:silkline_slinger|item:loottickets:ticket_extractor:1,item:loottickets:silkline_slinger:1",
        "wand_upgrade:loottickets:tool_pickaxe|item:loottickets:ticket_extractor:1,minecraft:chests/*:4,item:minecraft:stone_pickaxe:1",
        "wand_upgrade:loottickets:tool_shovel|item:loottickets:ticket_extractor:1,minecraft:chests/*:4,item:minecraft:stone_shovel:1",
        "wand_upgrade:loottickets:tool_axe|item:loottickets:ticket_extractor:1,minecraft:chests/*:4,item:minecraft:stone_axe:1",
        "wand_upgrade:loottickets:tool_shears|item:loottickets:ticket_extractor:1,minecraft:chests/*:4,item:minecraft:shears:1",
        "wand_upgrade:loottickets:tier_iron|item:loottickets:ticket_extractor:1,minecraft:chests/*:6,item:minecraft:iron_block:2",
        "wand_upgrade:loottickets:tier_diamond|item:loottickets:ticket_extractor:1,minecraft:chests/*:10,item:minecraft:diamond_block:1",
        "wand_upgrade:loottickets:spider_silk_touch|item:loottickets:ticket_extractor:1,spawner:minecraft:spider:2,spawner:minecraft:cave_spider:2,item:minecraft:cobweb:8",
        "loottickets:balloonium:8|minecraft:entities/ghast:1",
        "loottickets:splash_milk:4|minecraft:entities/cow:1,item:minecraft:glass_bottle:4",
        "loottickets:magic_dentures:6|minecraft:entities/witch:1,item:minecraft:mushroom_stew:1",
        "loottickets:cat_shame_billboard:1|minecraft:entities/cat:1,item:minecraft:oak_planks:4",
        "loottickets:tradering_wand:1|minecraft:entities/wandering_trader:1,item:minecraft:emerald_block:1,item:minecraft:stick:1",
        "loottickets:frienderman_box:1|minecraft:entities/enderman:2,item:minecraft:chest:1,item:minecraft:ender_pearl:1",
        "loottickets:frienderman_chest:1|minecraft:entities/enderman:1,item:minecraft:chest:1",
        "loottickets:base_in_a_box:1|minecraft:chests/*:16,item:minecraft:emerald_block:1,item:minecraft:red_bed:1,item:minecraft:crafting_table:1",
        "loottickets:base_in_a_box_v2:1|minecraft:chests/*:10,item:minecraft:white_wool:8,item:minecraft:furnace:1,item:minecraft:lantern:1"
    );

    private static final ModConfigSpec.BooleanValue AUTO_MERGE_NEW_DEFAULT_TRADES = BUILDER
        .comment("Automatically append newly added mod default prize trades when upgrading an existing config file")
        .define("prizes.autoMergeNewDefaults", true);

    private static final ModConfigSpec.ConfigValue<List<? extends String>> PRIZE_TRADES = BUILDER
        .comment("Prize trades and modular upgrades available at the Prize Counter.",
                 "Format: 'output|cost1,cost2,...'",
                 "Output formats:",
                 "  'modid:item_id:count'                      (e.g., 'minecraft:diamond:2')",
                 "  'ticket:namespace:loot_table_path:count'   (e.g., 'ticket:minecraft:chests/end_city_treasure:1')",
                 "  'spawner_ticket:namespace:entity_id:count' (e.g., 'spawner_ticket:minecraft:blaze:1')",
                 "  'spawner:namespace:entity_id:count'        (e.g., 'spawner:minecraft:blaze:1' for a placeable mob spawner)",
                 "  'enchanted_book:namespace:enchant:level'   (e.g., 'enchanted_book:loottickets:ticket_extraction:1')",
                 "  'sunglasses_upgrade:loottickets:<id>'      (blindness_immunity, goggles_of_revealing, clear_underwater, clear_lava, mob_outlines)",
                 "Ticket cost formats (comma-separated for multi-ticket costs):",
                 "  'namespace:loot_table_path:count'          - specific loot ticket  (e.g., 'minecraft:chests/simple_dungeon:5')",
                 "  'namespace:prefix/*:count'                 - loot table prefix     (e.g., 'minecraft:chests/village/*:4')",
                 "  'namespace:*:count'                        - any loot in namespace (e.g., 'minecraft:*:5' for vanilla loot tickets)",
                 "  '*:count' or 'any:count'                   - any loot ticket       (e.g., '*:8')",
                 "  'spawner:namespace:entity_id:count'        - specific spawner      (e.g., 'spawner:minecraft:blaze:1')",
                 "  'spawner:namespace:*:count'                - any spawner in ns     (e.g., 'spawner:minecraft:*:1')",
                 "  'spawner:*:count'                          - any spawner ticket    (e.g., 'spawner:*:2')",
                 "  'item:namespace:item_id:count'             - regular item catalyst (e.g., 'item:minecraft:glow_berries:1')")
        .defineListAllowEmpty("prizes.trades",
            DEFAULT_PRIZE_TRADES,
            Config::validatePrizeTradeString
        );

    private static final ModConfigSpec.BooleanValue SCAN_MODDED_STRUCTURES = BUILDER
        .comment("Scan modded structure NBT templates asynchronously in the background on server start/reload",
                 "to display which structures each loot ticket can be found in on the JEI tab.",
                 "Vanilla structures are always mapped instantly without scanning.")
        .define("jei.scanModdedStructures", true);

    private static final ModConfigSpec.IntValue CRUCIBLE_LEVELS_PER_BATCH = BUILDER
        .comment("Enchantment essence points required in an Enchantment Crucible to distill 1 Glimmering Gelatin.",
                 "Enchantment value scales by rarity weight, level fraction (level / maxLevel), and 1.5x for treasure enchantments.")
        .defineInRange("crucible.levelsPerBatch", 100, 1, 5000);

    private static final ModConfigSpec.IntValue CRUCIBLE_CURSES_PER_BATCH = BUILDER
        .comment("Curses melted into an Enchantment Crucible required to fill the secondary Curse bar and distill 1 Can of Cursed Soda")
        .defineInRange("crucible.cursesPerBatch", 5, 1, 64);

    private static final ModConfigSpec.ConfigValue<List<? extends String>> DUPLICATION_BLACKLIST = BUILDER
        .comment("Tickets that cannot be duplicated with Glimmering Gelatin.",
                 "Supported patterns: 'namespace:loot_table', 'namespace:*', 'namespace:prefix/*', '*',",
                 "'spawner:namespace:entity_id', 'spawner:namespace:*', 'spawner:*'")
        .defineListAllowEmpty("duplication.blacklist", List.of(), Config::validateDuplicationBlacklistString);

    private static final ModConfigSpec.ConfigValue<List<? extends String>> MOB_EXTRACTION_BLACKLIST = BUILDER
        .comment("Entity IDs excluded from the Mob Ticket Extraction enchantment (in addition to players, armor stands, and bosses)",
                 "Example: 'minecraft:villager'")
        .defineListAllowEmpty("mobExtraction.blacklist", List.of(), Config::validateLootTableString);

    private static final ModConfigSpec.IntValue GLOWBERRY_MAX_CHARGES = BUILDER
        .comment("Maximum stored charges for the Endless Glowberry Torch (0 = unlimited, no recharge needed)")
        .defineInRange("tools.glowberryMaxCharges", 32, 0, 256);

    private static final ModConfigSpec.IntValue GLOWBERRY_RECHARGE_SECONDS = BUILDER
        .comment("Seconds required for the Endless Glowberry Torch to regrow 1 charge")
        .defineInRange("tools.glowberryRechargeSeconds", 4, 1, 120);

    private static final ModConfigSpec.IntValue WAND_MAX_CHARGES = BUILDER
        .comment("Maximum shared rechargeable charges for an upgraded Ticket Wand (0 = unlimited)")
        .defineInRange("wand.maxCharges", 128, 0, 2048);

    private static final ModConfigSpec.IntValue WAND_RECHARGE_SECONDS = BUILDER
        .comment("Seconds required for an upgraded Ticket Wand to recharge 1 charge")
        .defineInRange("wand.rechargeSeconds", 2, 1, 120);

    private static final ModConfigSpec.IntValue WEBSHAFT_MAX_HEIGHT = BUILDER
        .comment("Maximum upward dig height (in blocks) for the Webshaft Weaver")
        .defineInRange("tools.webshaftMaxHeight", 64, 8, 256);

    private static final ModConfigSpec.IntValue WEBSHAFT_COOLDOWN_TICKS = BUILDER
        .comment("Cooldown duration in ticks for the Webshaft Weaver (20 ticks = 1 second)")
        .defineInRange("tools.webshaftCooldownTicks", 80, 0, 6000);

    private static final ModConfigSpec.IntValue WEBSHAFT_DECAY_SECONDS = BUILDER
        .comment("Seconds before placed Webshaft spider-silk blocks decay and vanish (0 = never decay)")
        .defineInRange("tools.webshaftDecaySeconds", 60, 0, 3600);

    private static final ModConfigSpec.IntValue SILKLINE_MAX_DISTANCE = BUILDER
        .comment("Maximum bridge distance (in blocks) for the Silkline Slinger")
        .defineInRange("tools.silklineMaxDistance", 32, 8, 128);

    private static final ModConfigSpec.IntValue SILKLINE_COOLDOWN_TICKS = BUILDER
        .comment("Cooldown duration in ticks for the Silkline Slinger (20 ticks = 1 second)")
        .defineInRange("tools.silklineCooldownTicks", 80, 0, 6000);

    private static final ModConfigSpec.IntValue ECHO_SIGHT_RANGE = BUILDER
        .comment("Radius in blocks for Chilled Sunglasses Echo Sight mob outlines")
        .defineInRange("sunglasses.echoSightRange", 32, 8, 128);

    private static final ModConfigSpec.IntValue CHEST_VISION_RANGE = BUILDER
        .comment("Short-range radius in blocks for Chilled Sunglasses Chest Vision highlights")
        .defineInRange("sunglasses.chestVisionRange", 24, 6, 64);

    private static final ModConfigSpec.IntValue TRAIL_FLAG_MAX_RANGE = BUILDER
        .comment("Maximum distance in blocks for a newly placed Trail Flag to link to the previous flag")
        .defineInRange("trailFlags.maxLinkRange", 64, 8, 256);

    private static final ModConfigSpec.IntValue TRAIL_FLAG_WAYPOINTS = BUILDER
        .comment("Number of waypoints shown per ghostly spline query when right-clicking a Trail Flag")
        .defineInRange("trailFlags.waypointsPerQuery", 16, 4, 64);

    private static final ModConfigSpec.IntValue CATALOG_CHEST_BLUEPRINT_COST = BUILDER
        .comment("Number of a Chest Loot Ticket that must be turned into the Loot Catalog to unlock its Ticket Printer blueprint")
        .defineInRange("catalog.chestBlueprintCost", 5, 1, 256);

    private static final ModConfigSpec.IntValue CATALOG_MOB_BLUEPRINT_COST = BUILDER
        .comment("Number of a Mob Loot Ticket that must be turned into the Loot Catalog to unlock its Ticket Printer blueprint")
        .defineInRange("catalog.mobBlueprintCost", 25, 1, 256);

    private static final ModConfigSpec.IntValue CATALOG_SPAWNER_BLUEPRINT_COST = BUILDER
        .comment("Number of a Spawner Ticket that must be turned into the Loot Catalog to unlock its Ticket Printer blueprint")
        .defineInRange("catalog.spawnerBlueprintCost", 2, 1, 64);

    private static final ModConfigSpec.IntValue CATALOG_DISCOVERIES_PER_GELATIN = BUILDER
        .comment("Grant 1 free Glimmering Gelatin every N newly discovered tickets in the Loot Catalog (0 = disabled)")
        .defineInRange("catalog.discoveriesPerGelatin", 10, 0, 256);

    private static final ModConfigSpec.IntValue PRINTER_GELATIN_COST = BUILDER
        .comment("Glimmering Gelatin consumed by the Ticket Printer per printed ticket copy")
        .defineInRange("printer.gelatinCostPerTicket", 1, 1, 64);

    private static final ModConfigSpec.IntValue PRINTER_PRINT_TICKS = BUILDER
        .comment("Ticks required for the Ticket Printer to print 1 ticket (20 ticks = 1 second)")
        .defineInRange("printer.printTimeTicks", 40, 1, 1200);

    private static final ModConfigSpec.ConfigValue<List<? extends String>> MODDED_TROPHY_FALLBACK_REWARDS = BUILDER
        .comment("Extra item rewards granted alongside the Modded Dimension Trophy when claiming 100% completion of a modded dimension.",
                 "Format: 'namespace:item_id:count'")
        .defineListAllowEmpty("trophies.moddedFallbackRewards",
            List.of("loottickets:glimmering_gelatin:4", "minecraft:diamond_block:1"),
            Config::validateRewardItemString
        );

    private static final ModConfigSpec.BooleanValue ENABLE_MOB_TICKET_SPAWNER_CRAFTING = BUILDER
        .comment("Enable trading a large stack of a mob's regular Mob Loot Tickets into a Spawner Ticket for that mob at the Prize Counter")
        .define("spawners.enableMobTicketSpawnerCrafting", true);

    private static final ModConfigSpec.IntValue MOB_TICKET_SPAWNER_COST = BUILDER
        .comment("Number of matching Mob Loot Tickets required to craft 1 Spawner Ticket for that mob")
        .defineInRange("spawners.mobTicketSpawnerCost", 64, 1, 256);

    private static final ModConfigSpec.ConfigValue<List<? extends String>> MOB_SPAWNER_BLACKLIST = BUILDER
        .comment("Entity IDs excluded from Mob Loot Ticket -> Spawner Ticket crafting (e.g. bosses)")
        .defineListAllowEmpty("spawners.mobSpawnerBlacklist",
            List.of("minecraft:warden", "minecraft:ender_dragon", "minecraft:wither", "minecraft:elder_guardian"),
            Config::validateLootTableString
        );

    private static final ModConfigSpec.BooleanValue ENABLE_STRUCTURE_BLOCK_REDEMPTION = BUILDER
        .comment("Enable redeeming a structure's Chest Loot Ticket for a Structure Material Crate of weighted building blocks from that structure")
        .define("structureBlocks.enabled", true);

    private static final ModConfigSpec.IntValue STRUCTURE_BAG_BLOCK_COUNT = BUILDER
        .comment("Approximate total building blocks granted when opening a Structure Material Crate")
        .defineInRange("structureBlocks.blocksPerBag", 48, 8, 128);

    private static final ModConfigSpec.ConfigValue<List<? extends String>> STRUCTURE_BLOCK_BLACKLIST = BUILDER
        .comment("High-value or unobtainable block IDs excluded from Structure Block Redemption palettes")
        .defineListAllowEmpty("structureBlocks.blacklist",
            List.of(
                "minecraft:gold_block",
                "minecraft:raw_gold_block",
                "minecraft:diamond_block",
                "minecraft:emerald_block",
                "minecraft:netherite_block",
                "minecraft:ancient_debris",
                "minecraft:iron_block",
                "minecraft:gilded_blackstone",
                "minecraft:sponge",
                "minecraft:wet_sponge",
                "minecraft:beacon",
                "minecraft:dragon_egg",
                "minecraft:budding_amethyst",
                "minecraft:reinforced_deepslate",
                "minecraft:spawner",
                "minecraft:trial_spawner",
                "minecraft:vault"
            ),
            Config::validateLootTableString
        );

    static final ModConfigSpec SPEC = BUILDER.build();

    public static Set<ResourceLocation> redemptionBlacklist = new HashSet<>();
    public static boolean enableSpawnerTickets = true;
    public static boolean enableSpawnerCrafting = true;
    public static int spawnerTradeCost = 4;
    public static boolean enableMobTicketSpawnerCrafting = true;
    public static int mobTicketSpawnerCost = 64;
    public static Set<ResourceLocation> mobSpawnerBlacklist = new HashSet<>();
    public static boolean enableStructureBlockRedemption = true;
    public static int structureBagBlockCount = 48;
    public static Set<ResourceLocation> structureBlockBlacklist = new HashSet<>();
    public static boolean enablePrizeTrades = true;
    public static boolean scanModdedStructures = true;
    public static List<PrizeTrade> prizeTrades = List.of();
    public static int crucibleLevelsPerBatch = 100;
    public static int crucibleCursesPerBatch = 5;
    public static List<String> duplicationBlacklist = List.of();
    public static Set<ResourceLocation> mobExtractionBlacklist = new HashSet<>();
    public static int glowberryMaxCharges = 32;
    public static int glowberryRechargeSeconds = 4;
    public static int wandMaxCharges = 128;
    public static int wandRechargeSeconds = 2;
    public static int webshaftMaxHeight = 64;
    public static int webshaftCooldownTicks = 80;
    public static int webshaftDecaySeconds = 60;
    public static int silklineMaxDistance = 32;
    public static int silklineCooldownTicks = 80;
    public static int echoSightRange = 32;
    public static int chestVisionRange = 24;
    public static int trailFlagMaxRange = 64;
    public static int trailFlagWaypoints = 16;
    public static int catalogChestBlueprintCost = 5;
    public static int catalogMobBlueprintCost = 25;
    public static int catalogSpawnerBlueprintCost = 2;
    public static int catalogDiscoveriesPerGelatin = 10;
    public static int printerGelatinCost = 1;
    public static int printerPrintTicks = 40;
    public static List<String> moddedTrophyFallbackRewards = List.of("loottickets:glimmering_gelatin:4", "minecraft:diamond_block:1");

    private static boolean validateLootTableString(Object obj) {
        if (obj instanceof String s) {
            return ResourceLocation.tryParse(s) != null;
        }
        return false;
    }

    private static boolean validateRewardItemString(Object obj) {
        if (!(obj instanceof String raw)) {
            return false;
        }
        String s = raw.trim();
        int lastColon = s.lastIndexOf(':');
        if (lastColon <= 0 || lastColon == s.length() - 1) {
            return false;
        }
        String itemPart = s.substring(0, lastColon);
        String countPart = s.substring(lastColon + 1);
        if (ResourceLocation.tryParse(itemPart) == null) {
            return false;
        }
        try {
            int count = Integer.parseInt(countPart);
            return count >= 1 && count <= 64;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static boolean validatePrizeTradeString(Object obj) {
        if (obj instanceof String s) {
            return PrizeTrade.parse(s) != null;
        }
        return false;
    }

    private static boolean validateDuplicationBlacklistString(Object obj) {
        if (!(obj instanceof String raw)) {
            return false;
        }
        String s = raw.trim();
        if (s.isEmpty()) {
            return false;
        }
        if (s.equals("*") || s.equals("spawner:*")) {
            return true;
        }
        if (s.startsWith("spawner:")) {
            s = s.substring("spawner:".length());
        }
        int colon = s.indexOf(':');
        if (colon <= 0 || colon == s.length() - 1) {
            return false;
        }
        String ns = s.substring(0, colon);
        String path = s.substring(colon + 1);
        if (!ResourceLocation.isValidNamespace(ns)) {
            return false;
        }
        if (path.equals("*")) {
            return true;
        }
        if (path.endsWith("*")) {
            String prefix = path.substring(0, path.length() - 1);
            return !prefix.isEmpty() && ResourceLocation.isValidPath(prefix);
        }
        return ResourceLocation.isValidPath(path);
    }

    @SubscribeEvent
    static void onLoad(final ModConfigEvent event) {
        if (event.getConfig().getSpec() != SPEC) {
            return;
        }

        Set<ResourceLocation> blacklist = new HashSet<>();
        for (String lootTableStr : REDEMPTION_BLACKLIST.get()) {
            ResourceLocation parsed = ResourceLocation.tryParse(lootTableStr);
            if (parsed != null) {
                blacklist.add(parsed);
            } else {
                LOGGER.error("Failed to parse redemption blacklist entry: {}", lootTableStr);
            }
        }
        redemptionBlacklist = blacklist;

        enableSpawnerTickets = ENABLE_SPAWNER_TICKETS.get();
        enableSpawnerCrafting = ENABLE_SPAWNER_CRAFTING.get();
        spawnerTradeCost = SPAWNER_TRADE_COST.get();
        enableMobTicketSpawnerCrafting = ENABLE_MOB_TICKET_SPAWNER_CRAFTING.get();
        mobTicketSpawnerCost = MOB_TICKET_SPAWNER_COST.get();
        enableStructureBlockRedemption = ENABLE_STRUCTURE_BLOCK_REDEMPTION.get();
        structureBagBlockCount = STRUCTURE_BAG_BLOCK_COUNT.get();
        enablePrizeTrades = ENABLE_PRIZE_TRADES.get();
        scanModdedStructures = SCAN_MODDED_STRUCTURES.get();
        crucibleLevelsPerBatch = CRUCIBLE_LEVELS_PER_BATCH.get();
        crucibleCursesPerBatch = CRUCIBLE_CURSES_PER_BATCH.get();
        glowberryMaxCharges = GLOWBERRY_MAX_CHARGES.get();
        glowberryRechargeSeconds = GLOWBERRY_RECHARGE_SECONDS.get();
        wandMaxCharges = WAND_MAX_CHARGES.get();
        wandRechargeSeconds = WAND_RECHARGE_SECONDS.get();
        webshaftMaxHeight = WEBSHAFT_MAX_HEIGHT.get();
        webshaftCooldownTicks = WEBSHAFT_COOLDOWN_TICKS.get();
        webshaftDecaySeconds = WEBSHAFT_DECAY_SECONDS.get();
        silklineMaxDistance = SILKLINE_MAX_DISTANCE.get();
        silklineCooldownTicks = SILKLINE_COOLDOWN_TICKS.get();
        echoSightRange = ECHO_SIGHT_RANGE.get();
        chestVisionRange = CHEST_VISION_RANGE.get();
        trailFlagMaxRange = TRAIL_FLAG_MAX_RANGE.get();
        trailFlagWaypoints = TRAIL_FLAG_WAYPOINTS.get();
        catalogChestBlueprintCost = CATALOG_CHEST_BLUEPRINT_COST.get();
        catalogMobBlueprintCost = CATALOG_MOB_BLUEPRINT_COST.get();
        catalogSpawnerBlueprintCost = CATALOG_SPAWNER_BLUEPRINT_COST.get();
        catalogDiscoveriesPerGelatin = CATALOG_DISCOVERIES_PER_GELATIN.get();
        printerGelatinCost = PRINTER_GELATIN_COST.get();
        printerPrintTicks = PRINTER_PRINT_TICKS.get();

        Set<ResourceLocation> mobSpBlack = new HashSet<>();
        for (String s : MOB_SPAWNER_BLACKLIST.get()) {
            ResourceLocation parsed = ResourceLocation.tryParse(s);
            if (parsed != null) {
                mobSpBlack.add(parsed);
            }
        }
        mobSpawnerBlacklist = mobSpBlack;

        Set<ResourceLocation> structBlack = new HashSet<>();
        for (String s : STRUCTURE_BLOCK_BLACKLIST.get()) {
            ResourceLocation parsed = ResourceLocation.tryParse(s);
            if (parsed != null) {
                structBlack.add(parsed);
            }
        }
        structureBlockBlacklist = structBlack;

        List<String> fallbackRewards = new ArrayList<>();
        for (String entry : MODDED_TROPHY_FALLBACK_REWARDS.get()) {
            if (validateRewardItemString(entry)) {
                fallbackRewards.add(entry.trim());
            } else {
                LOGGER.error("Failed to parse modded trophy fallback reward entry: {}", entry);
            }
        }
        moddedTrophyFallbackRewards = List.copyOf(fallbackRewards);

        List<String> dupBlacklist = new ArrayList<>();
        for (String entry : DUPLICATION_BLACKLIST.get()) {
            if (validateDuplicationBlacklistString(entry)) {
                dupBlacklist.add(entry.trim());
            } else {
                LOGGER.error("Failed to parse duplication blacklist entry: {}", entry);
            }
        }
        duplicationBlacklist = List.copyOf(dupBlacklist);

        Set<ResourceLocation> mobBlacklist = new HashSet<>();
        for (String entityStr : MOB_EXTRACTION_BLACKLIST.get()) {
            ResourceLocation parsed = ResourceLocation.tryParse(entityStr);
            if (parsed != null) {
                mobBlacklist.add(parsed);
            } else {
                LOGGER.error("Failed to parse mob extraction blacklist entry: {}", entityStr);
            }
        }
        mobExtractionBlacklist = mobBlacklist;

        List<PrizeTrade> parsedTrades = new ArrayList<>();
        Set<String> seenOutputs = new HashSet<>();
        for (String tradeStr : PRIZE_TRADES.get()) {
            PrizeTrade trade = PrizeTrade.parse(tradeStr);
            if (trade != null) {
                parsedTrades.add(trade);
                seenOutputs.add(trade.output().type() + ":" + trade.output().targetId());
            } else {
                LOGGER.error("Failed to parse prize trade: {}", tradeStr);
            }
        }
        if (AUTO_MERGE_NEW_DEFAULT_TRADES.get()) {
            int mergedCount = 0;
            for (String defaultStr : DEFAULT_PRIZE_TRADES) {
                PrizeTrade defTrade = PrizeTrade.parse(defaultStr);
                if (defTrade != null) {
                    String key = defTrade.output().type() + ":" + defTrade.output().targetId();
                    if (seenOutputs.add(key)) {
                        parsedTrades.add(defTrade);
                        mergedCount++;
                    }
                }
            }
            if (mergedCount > 0) {
                LOGGER.info("Auto-merged {} newly added default prize trade(s) into active trade list", mergedCount);
            }
        }
        prizeTrades = List.copyOf(parsedTrades);

        LOGGER.info("Loaded {} redemption blacklist entries, {} prize trades (enabled={})",
            redemptionBlacklist.size(), prizeTrades.size(), enablePrizeTrades);

        if (event instanceof ModConfigEvent.Reloading) {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server != null) {
                server.execute(() -> {
                    ModNetworking.syncPrizeTradesToAll(server);
                    ModNetworking.syncCatalogToAll(server);
                    com.leclowndu93150.loottickets.util.LootTableStructureResolver.startScanAsync(server);
                    com.leclowndu93150.loottickets.structure.StructureBlockRegistry.startScanAsync(server);
                });
            }
        }
    }

    public static boolean isLootTableRedeemable(ResourceLocation lootTable) {
        return redemptionBlacklist == null || !redemptionBlacklist.contains(lootTable);
    }

    public static boolean isEntityAllowedForMobExtraction(ResourceLocation entityId) {
        return entityId != null && (mobExtractionBlacklist == null || !mobExtractionBlacklist.contains(entityId));
    }

    public static boolean isMobSpawnerBlacklisted(ResourceLocation entityId) {
        return entityId != null && mobSpawnerBlacklist != null && mobSpawnerBlacklist.contains(entityId);
    }

    public static boolean isStructureBlockBlacklisted(ResourceLocation blockId) {
        return blockId != null && structureBlockBlacklist != null && structureBlockBlacklist.contains(blockId);
    }

    public static boolean isLootTableDuplicatable(ResourceLocation id) {
        if (id == null || duplicationBlacklist == null || duplicationBlacklist.isEmpty()) {
            return true;
        }
        for (String raw : duplicationBlacklist) {
            if (raw.startsWith("spawner:")) {
                continue;
            }
            if (matchesResourcePattern(raw, id)) {
                return false;
            }
        }
        return true;
    }

    public static boolean isSpawnerDuplicatable(ResourceLocation entityId) {
        if (entityId == null || duplicationBlacklist == null || duplicationBlacklist.isEmpty()) {
            return true;
        }
        for (String raw : duplicationBlacklist) {
            if (!raw.startsWith("spawner:")) {
                continue;
            }
            String pattern = raw.substring("spawner:".length());
            if (matchesResourcePattern(pattern, entityId)) {
                return false;
            }
        }
        return true;
    }

    private static boolean matchesResourcePattern(String pattern, ResourceLocation id) {
        if (pattern.equals("*")) {
            return true;
        }
        int colon = pattern.indexOf(':');
        if (colon <= 0 || colon == pattern.length() - 1) {
            return false;
        }
        String ns = pattern.substring(0, colon);
        String path = pattern.substring(colon + 1);
        if (!id.getNamespace().equals(ns)) {
            return false;
        }
        if (path.equals("*")) {
            return true;
        }
        if (path.endsWith("*")) {
            return id.getPath().startsWith(path.substring(0, path.length() - 1));
        }
        return id.getPath().equals(path);
    }
}
