package com.leclowndu93150.loottickets.compat.jei;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.block.RedemptionCenterScreen;
import com.leclowndu93150.loottickets.item.LootTicketItem;
import com.leclowndu93150.loottickets.item.SpawnerTicketItem;
import com.leclowndu93150.loottickets.item.container.TicketBagScreen;
import com.leclowndu93150.loottickets.network.ClientLootTableCache;
import com.leclowndu93150.loottickets.network.ClientPrizeTradeCache;
import com.leclowndu93150.loottickets.network.LootTableSyncPayload;
import com.leclowndu93150.loottickets.prize.PrizeTrade;
import com.leclowndu93150.loottickets.registry.ModBlocks;
import com.leclowndu93150.loottickets.registry.ModItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

import java.util.*;

@JeiPlugin
public class LootTicketsJEIPlugin implements IModPlugin {

    private static final ResourceLocation PLUGIN_ID = ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "jei_plugin");
    private static IJeiRuntime jeiRuntime;
    private static final List<PrizeTradeRecipe> registeredPrizeRecipes = new ArrayList<>();
    private static final List<CrucibleRecipe> registeredCrucibleRecipes = new ArrayList<>();
    private static final List<TicketPrinterRecipe> registeredPrinterRecipes = new ArrayList<>();

    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_ID;
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        registration.registerSubtypeInterpreter(
            VanillaTypes.ITEM_STACK,
            ModItems.LOOT_TICKET.get(),
            LootTicketSubtypeInterpreter.INSTANCE
        );
        registration.registerSubtypeInterpreter(
            VanillaTypes.ITEM_STACK,
            ModItems.MOB_TICKET.get(),
            LootTicketSubtypeInterpreter.INSTANCE
        );
        registration.registerSubtypeInterpreter(
            VanillaTypes.ITEM_STACK,
            ModItems.SPAWNER_TICKET.get(),
            SpawnerTicketSubtypeInterpreter.INSTANCE
        );
        registration.registerSubtypeInterpreter(
            VanillaTypes.ITEM_STACK,
            ModItems.CHILLED_SUNGLASSES.get(),
            ChilledSunglassesSubtypeInterpreter.INSTANCE
        );
        registration.registerSubtypeInterpreter(
            VanillaTypes.ITEM_STACK,
            ModItems.TICKET_EXTRACTOR.get(),
            TicketExtractorSubtypeInterpreter.INSTANCE
        );
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        var guiHelper = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
            new LootTicketRecipeCategory(guiHelper),
            new PrizeTradeRecipeCategory(guiHelper),
            new CrucibleRecipeCategory(guiHelper),
            new TicketPrinterRecipeCategory(guiHelper)
        );
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registeredPrizeRecipes.clear();
        registeredPrizeRecipes.addAll(buildPrizeRecipes());
        if (!registeredPrizeRecipes.isEmpty()) {
            registration.addRecipes(PrizeTradeRecipeCategory.RECIPE_TYPE, registeredPrizeRecipes);
        }

        registeredCrucibleRecipes.clear();
        registeredCrucibleRecipes.addAll(buildCrucibleRecipes());
        if (!registeredCrucibleRecipes.isEmpty()) {
            registration.addRecipes(CrucibleRecipeCategory.RECIPE_TYPE, registeredCrucibleRecipes);
        }

        registeredPrinterRecipes.clear();
        registeredPrinterRecipes.addAll(buildPrinterRecipes());
        if (!registeredPrinterRecipes.isEmpty()) {
            registration.addRecipes(TicketPrinterRecipeCategory.RECIPE_TYPE, registeredPrinterRecipes);
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(
            new ItemStack(ModBlocks.REDEMPTION_CENTER_ITEM.get()),
            LootTicketRecipeCategory.RECIPE_TYPE
        );
        registration.addRecipeCatalyst(
            new ItemStack(ModItems.LOOT_TICKET.get()),
            LootTicketRecipeCategory.RECIPE_TYPE
        );
        registration.addRecipeCatalyst(
            new ItemStack(ModItems.MOB_TICKET.get()),
            LootTicketRecipeCategory.RECIPE_TYPE
        );
        registration.addRecipeCatalyst(
            new ItemStack(ModBlocks.PRIZE_COUNTER_ITEM.get()),
            PrizeTradeRecipeCategory.RECIPE_TYPE
        );
        registration.addRecipeCatalyst(
            new ItemStack(ModBlocks.ENCHANTMENT_CRUCIBLE_ITEM.get()),
            CrucibleRecipeCategory.RECIPE_TYPE
        );
        registration.addRecipeCatalyst(
            new ItemStack(ModBlocks.TICKET_PRINTER_ITEM.get()),
            TicketPrinterRecipeCategory.RECIPE_TYPE
        );
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(RedemptionCenterScreen.class, new IGuiContainerHandler<>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(RedemptionCenterScreen containerScreen) {
                return containerScreen.getExtraGuiAreas();
            }
        });
        registration.addGuiContainerHandler(com.leclowndu93150.loottickets.block.PrizeCounterScreen.class, new IGuiContainerHandler<>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(com.leclowndu93150.loottickets.block.PrizeCounterScreen containerScreen) {
                return containerScreen.getExtraGuiAreas();
            }
        });
        registration.addRecipeClickArea(
            com.leclowndu93150.loottickets.block.PrizeCounterScreen.class,
            80, 38, 26, 14,
            PrizeTradeRecipeCategory.RECIPE_TYPE
        );
        registration.addGuiContainerHandler(com.leclowndu93150.loottickets.block.TicketPrinterScreen.class, new IGuiContainerHandler<>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(com.leclowndu93150.loottickets.block.TicketPrinterScreen containerScreen) {
                return containerScreen.getExtraGuiAreas();
            }
        });
        registration.addGuiContainerHandler(TicketBagScreen.class, new IGuiContainerHandler<>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(TicketBagScreen containerScreen) {
                return containerScreen.getExtraGuiAreas();
            }
        });
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        jeiRuntime = runtime;
        onPrizeTradesReceived();
        if (!ClientLootTableCache.getLootTables().isEmpty()) {
            onLootTablesReceived();
        }
        onCatalogReceived();
        registerWandUpgradeIngredients(runtime);
    }

    private static void registerWandUpgradeIngredients(IJeiRuntime runtime) {
        List<ItemStack> wandStacks = new ArrayList<>();
        for (PrizeTrade trade : ClientPrizeTradeCache.getPrizeTrades()) {
            if (trade.output().type() == PrizeTrade.OutputType.WAND_UPGRADE) {
                ItemStack preview = new ItemStack(ModItems.TICKET_EXTRACTOR.get());
                com.leclowndu93150.loottickets.item.TicketExtractorItem.setUpgrades(
                    preview,
                    com.leclowndu93150.loottickets.component.WandUpgrades.EMPTY.withUpgrade(trade.output().targetId())
                );
                if (!preview.isEmpty()) {
                    wandStacks.add(preview);
                }
            }
        }
        if (!wandStacks.isEmpty()) {
            try {
                runtime.getIngredientManager().addIngredientsAtRuntime(VanillaTypes.ITEM_STACK, wandStacks);
            } catch (Exception ignored) {
            }
        }
    }

    public static void onLootTablesReceived() {
        if (jeiRuntime == null) {
            return;
        }

        List<LootTicketRecipe> recipes = buildLootRecipes();
        if (!recipes.isEmpty()) {
            jeiRuntime.getRecipeManager().addRecipes(LootTicketRecipeCategory.RECIPE_TYPE, recipes);
        }
    }

    public static void onCatalogReceived() {
        if (jeiRuntime == null) {
            return;
        }
        if (!registeredPrinterRecipes.isEmpty()) {
            try {
                jeiRuntime.getRecipeManager().hideRecipes(TicketPrinterRecipeCategory.RECIPE_TYPE, List.copyOf(registeredPrinterRecipes));
            } catch (Exception ignored) {
            }
        }
        registeredPrinterRecipes.clear();
        registeredPrinterRecipes.addAll(buildPrinterRecipes());
        if (!registeredPrinterRecipes.isEmpty()) {
            jeiRuntime.getRecipeManager().addRecipes(TicketPrinterRecipeCategory.RECIPE_TYPE, registeredPrinterRecipes);
        }
    }

    public static void onPrizeTradesReceived() {
        if (jeiRuntime == null) {
            return;
        }

        if (!registeredPrizeRecipes.isEmpty()) {
            try {
                jeiRuntime.getRecipeManager().hideRecipes(PrizeTradeRecipeCategory.RECIPE_TYPE, List.copyOf(registeredPrizeRecipes));
            } catch (Exception ignored) {
            }
        }
        registeredPrizeRecipes.clear();
        registeredPrizeRecipes.addAll(buildPrizeRecipes());
        if (!registeredPrizeRecipes.isEmpty()) {
            jeiRuntime.getRecipeManager().addRecipes(PrizeTradeRecipeCategory.RECIPE_TYPE, registeredPrizeRecipes);
        }

        if (!registeredCrucibleRecipes.isEmpty()) {
            try {
                jeiRuntime.getRecipeManager().hideRecipes(CrucibleRecipeCategory.RECIPE_TYPE, List.copyOf(registeredCrucibleRecipes));
            } catch (Exception ignored) {
            }
        }
        registeredCrucibleRecipes.clear();
        registeredCrucibleRecipes.addAll(buildCrucibleRecipes());
        if (!registeredCrucibleRecipes.isEmpty()) {
            jeiRuntime.getRecipeManager().addRecipes(CrucibleRecipeCategory.RECIPE_TYPE, registeredCrucibleRecipes);
        }
    }

    private static List<PrizeTradeRecipe> buildPrizeRecipes() {
        List<PrizeTradeRecipe> recipes = new ArrayList<>();
        if (!ClientPrizeTradeCache.isEnabled()) {
            return recipes;
        }
        List<PrizeTrade> trades = ClientPrizeTradeCache.getPrizeTrades();
        for (int i = 0; i < trades.size(); i++) {
            PrizeTrade trade = trades.get(i);
            if (!trade.hasAllRequiredItemsPresent()) {
                continue;
            }
            ResourceLocation uid = ResourceLocation.fromNamespaceAndPath(
                LootTickets.MODID,
                "prize_" + i + "_" + sanitizePath(trade.output().targetId().getPath())
            );
            recipes.add(new PrizeTradeRecipe(uid, trade));
        }
        if (ClientPrizeTradeCache.isSpawnerCraftingEnabled()) {
            int spawnerCost = ClientPrizeTradeCache.getSpawnerTradeCost();
            recipes.add(new PrizeTradeRecipe(
                ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "prize_dynamic_spawner"),
                PrizeTrade.createSpawnerPreviewTrade(spawnerCost)
            ));
        }
        if (ClientPrizeTradeCache.isMobToSpawnerEnabled()) {
            int mobCost = ClientPrizeTradeCache.getMobToSpawnerCost();
            recipes.add(new PrizeTradeRecipe(
                ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "prize_dynamic_mob_to_spawner"),
                PrizeTrade.createMobToSpawnerPreviewTrade(mobCost)
            ));
        }
        if (ClientPrizeTradeCache.isStructureBlockRedemptionEnabled()) {
            recipes.add(new PrizeTradeRecipe(
                ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "prize_dynamic_structure_blocks"),
                PrizeTrade.createStructureBlockPreviewTrade()
            ));
        }
        return recipes;
    }

    private static List<TicketPrinterRecipe> buildPrinterRecipes() {
        int cost = com.leclowndu93150.loottickets.network.ClientCatalogCache.getPrinterGelatinCost();
        return List.of(new TicketPrinterRecipe(
            ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "ticket_printer_" + cost),
            cost
        ));
    }

    private static List<CrucibleRecipe> buildCrucibleRecipes() {
        int essence = ClientPrizeTradeCache.getCrucibleLevelsPerBatch();
        int curses = ClientPrizeTradeCache.getCrucibleCursesPerBatch();
        return List.of(
            new CrucibleRecipe(
                ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "enchantment_crucible_essence_" + essence),
                essence,
                false
            ),
            new CrucibleRecipe(
                ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "enchantment_crucible_curses_" + curses),
                curses,
                true
            )
        );
    }

    private static String sanitizePath(String path) {
        return path.replaceAll("[^a-z0-9_./-]", "_");
    }

    private static List<LootTicketRecipe> buildLootRecipes() {
        List<LootTicketRecipe> recipes = new ArrayList<>();

        Map<ResourceLocation, List<LootTableSyncPayload.LootEntryData>> cachedTables = ClientLootTableCache.getLootTables();

        for (Map.Entry<ResourceLocation, List<LootTableSyncPayload.LootEntryData>> entry : cachedTables.entrySet()) {
            ResourceKey<LootTable> tableKey = ResourceKey.create(Registries.LOOT_TABLE, entry.getKey());

            List<LootTicketRecipe.LootEntry> lootEntries = new ArrayList<>();
            for (LootTableSyncPayload.LootEntryData data : entry.getValue()) {
                lootEntries.add(new LootTicketRecipe.LootEntry(new ItemStack(data.item()), data.chance(), data.conditional()));
            }

            if (!lootEntries.isEmpty()) {
                recipes.add(new LootTicketRecipe(tableKey, lootEntries));
            }
        }

        recipes.sort(Comparator.comparing(a -> a.lootTable().location()));

        return recipes;
    }
}
