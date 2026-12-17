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
        .comment("Loot tables that cannot be redeemed in the Redemption Center",
                 "These tables cause lag or other issues when generated (e.g., explorer maps)")
        .defineListAllowEmpty("redemption.blacklist",
            List.of(
                "minecraft:chests/shipwreck_map"
            ),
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
        .comment("Enable the Prize Exchange tab in the Loot Redemption Center")
        .define("prizes.enabled", true);

    private static final ModConfigSpec.ConfigValue<List<? extends String>> PRIZE_TRADES = BUILDER
        .comment("Prize trades available in the Redemption Center's Prizes tab.",
                 "Format: 'output|cost1,cost2,...'",
                 "Output formats:",
                 "  'modid:item_id:count'                      (e.g., 'minecraft:diamond:2')",
                 "  'ticket:namespace:loot_table_path:count'   (e.g., 'ticket:minecraft:chests/end_city_treasure:1')",
                 "  'spawner_ticket:namespace:entity_id:count' (e.g., 'spawner_ticket:minecraft:blaze:1')",
                 "  'spawner:namespace:entity_id:count'        (e.g., 'spawner:minecraft:blaze:1' for a placeable mob spawner)",
                 "  'enchanted_book:namespace:enchant:level'   (e.g., 'enchanted_book:loottickets:ticket_extraction:1')",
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
            List.of(
                "minecraft:emerald:4|minecraft:*:2",
                "minecraft:name_tag:1|minecraft:*:3",
                "minecraft:saddle:1|minecraft:*:3",
                "minecraft:golden_apple:1|minecraft:*:4",
                "minecraft:diamond:1|minecraft:*:5",
                "loottickets:ticket_bag:1|minecraft:*:8",
                "enchanted_book:loottickets:ticket_extraction:1|minecraft:*:12",
                "loottickets:endless_glowberry_torch:1|spawner:minecraft:skeleton:3,item:minecraft:glow_berries:1",
                "loottickets:glow_marker:1|spawner:minecraft:silverfish:1,item:loottickets:endless_glowberry_torch:1",
                "loottickets:endless_mystery_meat:1|spawner:minecraft:zombie:4,item:minecraft:lava_bucket:1",
                "loottickets:chilled_sunglasses:1|spawner:minecraft:blaze:1,item:minecraft:blue_ice:16",
                "loottickets:webshaft_weaver:1|spawner:minecraft:cave_spider:3,item:minecraft:diamond_pickaxe:1",
                "loottickets:silkline_slinger:1|spawner:minecraft:spider:3,item:minecraft:fishing_rod:1",
                "loottickets:enchantment_crucible:1|spawner:minecraft:magma_cube:1,item:minecraft:nether_star:1"
            ),
            Config::validatePrizeTradeString
        );

    private static final ModConfigSpec.BooleanValue SCAN_MODDED_STRUCTURES = BUILDER
        .comment("Scan modded structure NBT templates asynchronously in the background on server start/reload",
                 "to display which structures each loot ticket can be found in on the JEI tab.",
                 "Vanilla structures are always mapped instantly without scanning.")
        .define("jei.scanModdedStructures", true);

    static final ModConfigSpec SPEC = BUILDER.build();

    public static Set<ResourceLocation> redemptionBlacklist = new HashSet<>();
    public static boolean enableSpawnerTickets = true;
    public static boolean enableSpawnerCrafting = true;
    public static int spawnerTradeCost = 4;
    public static boolean enablePrizeTrades = true;
    public static boolean scanModdedStructures = true;
    public static List<PrizeTrade> prizeTrades = List.of();

    private static boolean validateLootTableString(Object obj) {
        if (obj instanceof String s) {
            return ResourceLocation.tryParse(s) != null;
        }
        return false;
    }

    private static boolean validatePrizeTradeString(Object obj) {
        if (obj instanceof String s) {
            return PrizeTrade.parse(s) != null;
        }
        return false;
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
        enablePrizeTrades = ENABLE_PRIZE_TRADES.get();
        scanModdedStructures = SCAN_MODDED_STRUCTURES.get();

        List<PrizeTrade> parsedTrades = new ArrayList<>();
        for (String tradeStr : PRIZE_TRADES.get()) {
            PrizeTrade trade = PrizeTrade.parse(tradeStr);
            if (trade != null) {
                parsedTrades.add(trade);
            } else {
                LOGGER.error("Failed to parse prize trade: {}", tradeStr);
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
                    com.leclowndu93150.loottickets.util.LootTableStructureResolver.startScanAsync(server);
                });
            }
        }
    }

    public static boolean isLootTableRedeemable(ResourceLocation lootTable) {
        return redemptionBlacklist == null || !redemptionBlacklist.contains(lootTable);
    }
}
