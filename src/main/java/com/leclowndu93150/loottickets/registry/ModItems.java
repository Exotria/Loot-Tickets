package com.leclowndu93150.loottickets.registry;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.item.ChilledSunglassesItem;
import com.leclowndu93150.loottickets.item.EndlessGlowberryTorchItem;
import com.leclowndu93150.loottickets.item.EndlessMysteryMeatItem;
import com.leclowndu93150.loottickets.item.GlimmeringCompassItem;
import com.leclowndu93150.loottickets.item.GlimmeringGelatinItem;
import com.leclowndu93150.loottickets.item.GlowMarkerItem;
import com.leclowndu93150.loottickets.item.LootTicketItem;
import com.leclowndu93150.loottickets.item.SilklineSlingerItem;
import com.leclowndu93150.loottickets.item.SpawnerTicketItem;
import com.leclowndu93150.loottickets.item.TicketBagItem;
import com.leclowndu93150.loottickets.item.TicketExtractorItem;
import com.leclowndu93150.loottickets.item.WebshaftWeaverItem;
import net.minecraft.world.food.Foods;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LootTickets.MODID);

    public static final DeferredItem<TicketExtractorItem> TICKET_EXTRACTOR = ITEMS.register(
        "ticket_extractor",
        () -> new TicketExtractorItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredItem<LootTicketItem> LOOT_TICKET = ITEMS.register(
        "loot_ticket",
        () -> new LootTicketItem(new Item.Properties().stacksTo(64))
    );

    public static final DeferredItem<SpawnerTicketItem> SPAWNER_TICKET = ITEMS.register(
        "spawner_ticket",
        () -> new SpawnerTicketItem(new Item.Properties().stacksTo(64))
    );

    public static final DeferredItem<TicketBagItem> TICKET_BAG = ITEMS.register(
        "ticket_bag",
        () -> new TicketBagItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredItem<EndlessGlowberryTorchItem> ENDLESS_GLOWBERRY_TORCH = ITEMS.register(
        "endless_glowberry_torch",
        () -> new EndlessGlowberryTorchItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON))
    );

    public static final DeferredItem<GlowMarkerItem> GLOW_MARKER = ITEMS.register(
        "glow_marker",
        () -> new GlowMarkerItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE))
    );

    public static final DeferredItem<EndlessMysteryMeatItem> ENDLESS_MYSTERY_MEAT = ITEMS.register(
        "endless_mystery_meat",
        () -> new EndlessMysteryMeatItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).food(Foods.ROTTEN_FLESH))
    );

    public static final DeferredItem<ChilledSunglassesItem> CHILLED_SUNGLASSES = ITEMS.register(
        "chilled_sunglasses",
        () -> new ChilledSunglassesItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE))
    );

    public static final DeferredItem<WebshaftWeaverItem> WEBSHAFT_WEAVER = ITEMS.register(
        "webshaft_weaver",
        () -> new WebshaftWeaverItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE))
    );

    public static final DeferredItem<SilklineSlingerItem> SILKLINE_SLINGER = ITEMS.register(
        "silkline_slinger",
        () -> new SilklineSlingerItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE))
    );

    public static final DeferredItem<GlimmeringGelatinItem> GLIMMERING_GELATIN = ITEMS.register(
        "glimmering_gelatin",
        () -> new GlimmeringGelatinItem(new Item.Properties().stacksTo(64).rarity(Rarity.RARE))
    );

    public static final DeferredItem<GlimmeringCompassItem> GLIMMERING_COMPASS = ITEMS.register(
        "glimmering_compass",
        () -> new GlimmeringCompassItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE))
    );
}
