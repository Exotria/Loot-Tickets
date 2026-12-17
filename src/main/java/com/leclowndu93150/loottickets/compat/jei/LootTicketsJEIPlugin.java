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
            ModItems.SPAWNER_TICKET.get(),
            SpawnerTicketSubtypeInterpreter.INSTANCE
        );
        registration.registerSubtypeInterpreter(
            VanillaTypes.ITEM_STACK,
            ModItems.CHILLED_SUNGLASSES.get(),
            ChilledSunglassesSubtypeInterpreter.INSTANCE
        );
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        var guiHelper = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
            new LootTicketRecipeCategory(guiHelper),
            new PrizeTradeRecipeCategory(guiHelper),
            new CrucibleRecipeCategory(guiHelper)
        );
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        List<RecipeHolder<CraftingRecipe>> duplicationExamples = new ArrayList<>();

        ItemStack sampleLootTicket = LootTicketItem.createTicket(ModItems.LOOT_TICKET.get(), BuiltInLootTables.SIMPLE_DUNGEON);
        duplicationExamples.add(new RecipeHolder<>(
            ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "jei_duplicate_loot_ticket"),
            new ShapelessRecipe(
                "loottickets.ticket_duplication",
                CraftingBookCategory.MISC,
                sampleLootTicket.copyWithCount(2),
                NonNullList.of(
                    Ingredient.EMPTY,
                    Ingredient.of(ModItems.GLIMMERING_GELATIN.get()),
                    DataComponentIngredient.of(false, sampleLootTicket)
                )
            )
        ));

        ItemStack sampleSpawnerTicket = SpawnerTicketItem.createTicket(
            ModItems.SPAWNER_TICKET.get(),
            ResourceLocation.withDefaultNamespace("blaze")
        );
        duplicationExamples.add(new RecipeHolder<>(
            ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "jei_duplicate_spawner_ticket"),
            new ShapelessRecipe(
                "loottickets.ticket_duplication",
                CraftingBookCategory.MISC,
                sampleSpawnerTicket.copyWithCount(2),
                NonNullList.of(
                    Ingredient.EMPTY,
                    Ingredient.of(ModItems.GLIMMERING_GELATIN.get()),
                    DataComponentIngredient.of(false, sampleSpawnerTicket)
                )
            )
        ));

        // Chilled Sunglasses modular upgrades
        ItemStack baseGlasses = new ItemStack(ModItems.CHILLED_SUNGLASSES.get());

        // 1. Blindness & Darkness Immunity (Nether Star + any Ancient City Loot Ticket)
        Ingredient ancientCityTickets = net.neoforged.neoforge.common.crafting.CompoundIngredient.of(
            DataComponentIngredient.of(false, LootTicketItem.createTicket(ModItems.LOOT_TICKET.get(), BuiltInLootTables.ANCIENT_CITY)),
            DataComponentIngredient.of(false, LootTicketItem.createTicket(ModItems.LOOT_TICKET.get(), BuiltInLootTables.ANCIENT_CITY_ICE_BOX))
        );
        ItemStack blindnessGlasses = baseGlasses.copy();
        com.leclowndu93150.loottickets.item.ChilledSunglassesItem.setUpgrades(
            blindnessGlasses,
            com.leclowndu93150.loottickets.component.SunglassesUpgrades.EMPTY.withBlindnessImmunity()
        );
        duplicationExamples.add(new RecipeHolder<>(
            ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "jei_sunglasses_blindness_immunity"),
            new ShapelessRecipe(
                "loottickets.sunglasses_upgrade",
                CraftingBookCategory.EQUIPMENT,
                blindnessGlasses,
                NonNullList.of(
                    Ingredient.EMPTY,
                    Ingredient.of(ModItems.CHILLED_SUNGLASSES.get()),
                    Ingredient.of(net.minecraft.world.item.Items.NETHER_STAR),
                    ancientCityTickets
                )
            )
        ));

        // 2. Clear Underwater Vision (Slime Block + any Shipwreck Loot Ticket)
        Ingredient shipwreckTickets = net.neoforged.neoforge.common.crafting.CompoundIngredient.of(
            DataComponentIngredient.of(false, LootTicketItem.createTicket(ModItems.LOOT_TICKET.get(), BuiltInLootTables.SHIPWRECK_TREASURE)),
            DataComponentIngredient.of(false, LootTicketItem.createTicket(ModItems.LOOT_TICKET.get(), BuiltInLootTables.SHIPWRECK_SUPPLY)),
            DataComponentIngredient.of(false, LootTicketItem.createTicket(ModItems.LOOT_TICKET.get(), BuiltInLootTables.SHIPWRECK_MAP))
        );
        ItemStack underwaterGlasses = baseGlasses.copy();
        com.leclowndu93150.loottickets.item.ChilledSunglassesItem.setUpgrades(
            underwaterGlasses,
            com.leclowndu93150.loottickets.component.SunglassesUpgrades.EMPTY.withClearUnderwater()
        );
        duplicationExamples.add(new RecipeHolder<>(
            ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "jei_sunglasses_clear_underwater"),
            new ShapelessRecipe(
                "loottickets.sunglasses_upgrade",
                CraftingBookCategory.EQUIPMENT,
                underwaterGlasses,
                NonNullList.of(
                    Ingredient.EMPTY,
                    Ingredient.of(ModItems.CHILLED_SUNGLASSES.get()),
                    Ingredient.of(net.minecraft.world.item.Items.SLIME_BLOCK),
                    shipwreckTickets
                )
            )
        ));

        // 3. Clear Lava Vision (Magma Cream + any Bastion Remnant Loot Ticket)
        Ingredient bastionTickets = net.neoforged.neoforge.common.crafting.CompoundIngredient.of(
            DataComponentIngredient.of(false, LootTicketItem.createTicket(ModItems.LOOT_TICKET.get(), BuiltInLootTables.BASTION_TREASURE)),
            DataComponentIngredient.of(false, LootTicketItem.createTicket(ModItems.LOOT_TICKET.get(), BuiltInLootTables.BASTION_OTHER)),
            DataComponentIngredient.of(false, LootTicketItem.createTicket(ModItems.LOOT_TICKET.get(), BuiltInLootTables.BASTION_BRIDGE)),
            DataComponentIngredient.of(false, LootTicketItem.createTicket(ModItems.LOOT_TICKET.get(), BuiltInLootTables.BASTION_HOGLIN_STABLE))
        );
        ItemStack lavaGlasses = baseGlasses.copy();
        com.leclowndu93150.loottickets.item.ChilledSunglassesItem.setUpgrades(
            lavaGlasses,
            com.leclowndu93150.loottickets.component.SunglassesUpgrades.EMPTY.withClearLava()
        );
        duplicationExamples.add(new RecipeHolder<>(
            ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "jei_sunglasses_clear_lava"),
            new ShapelessRecipe(
                "loottickets.sunglasses_upgrade",
                CraftingBookCategory.EQUIPMENT,
                lavaGlasses,
                NonNullList.of(
                    Ingredient.EMPTY,
                    Ingredient.of(ModItems.CHILLED_SUNGLASSES.get()),
                    Ingredient.of(net.minecraft.world.item.Items.MAGMA_CREAM),
                    bastionTickets
                )
            )
        ));

        // 4. Mob Outlines Through Walls (Amethyst Shard + Warden Loot Ticket)
        ItemStack wardenTicket = LootTicketItem.createTicket(
            ModItems.LOOT_TICKET.get(),
            ResourceKey.create(Registries.LOOT_TABLE, com.leclowndu93150.loottickets.recipe.SunglassesUpgradeRecipe.WARDEN_LOOT_TABLE)
        );
        ItemStack outlineGlasses = baseGlasses.copy();
        com.leclowndu93150.loottickets.item.ChilledSunglassesItem.setUpgrades(
            outlineGlasses,
            com.leclowndu93150.loottickets.component.SunglassesUpgrades.EMPTY.withMobOutlines()
        );
        duplicationExamples.add(new RecipeHolder<>(
            ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "jei_sunglasses_mob_outlines"),
            new ShapelessRecipe(
                "loottickets.sunglasses_upgrade",
                CraftingBookCategory.EQUIPMENT,
                outlineGlasses,
                NonNullList.of(
                    Ingredient.EMPTY,
                    Ingredient.of(ModItems.CHILLED_SUNGLASSES.get()),
                    Ingredient.of(net.minecraft.world.item.Items.AMETHYST_SHARD),
                    DataComponentIngredient.of(false, wardenTicket)
                )
            )
        ));

        // 5. Thaumaturge Goggles of Revealing (only shown in JEI when Thaumaturge is installed)
        net.minecraft.core.registries.BuiltInRegistries.ITEM
            .getOptional(com.leclowndu93150.loottickets.item.ChilledSunglassesItem.THAUMATURGE_GOGGLES_ITEM_ID)
            .ifPresent(gogglesItem -> {
                ItemStack revealingGlasses = baseGlasses.copy();
                com.leclowndu93150.loottickets.item.ChilledSunglassesItem.setUpgrades(
                    revealingGlasses,
                    com.leclowndu93150.loottickets.component.SunglassesUpgrades.EMPTY.withGogglesOfRevealing()
                );
                duplicationExamples.add(new RecipeHolder<>(
                    ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "jei_sunglasses_goggles_revealing"),
                    new ShapelessRecipe(
                        "loottickets.sunglasses_upgrade",
                        CraftingBookCategory.EQUIPMENT,
                        revealingGlasses,
                        NonNullList.of(
                            Ingredient.EMPTY,
                            Ingredient.of(ModItems.CHILLED_SUNGLASSES.get()),
                            Ingredient.of(gogglesItem)
                        )
                    )
                ));
            });

        registration.addRecipes(RecipeTypes.CRAFTING, duplicationExamples);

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
            new ItemStack(ModBlocks.REDEMPTION_CENTER_ITEM.get()),
            PrizeTradeRecipeCategory.RECIPE_TYPE
        );
        registration.addRecipeCatalyst(
            new ItemStack(ModBlocks.ENCHANTMENT_CRUCIBLE_ITEM.get()),
            CrucibleRecipeCategory.RECIPE_TYPE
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
        return recipes;
    }

    private static List<CrucibleRecipe> buildCrucibleRecipes() {
        return List.of(new CrucibleRecipe(
            ResourceLocation.fromNamespaceAndPath(
                LootTickets.MODID,
                "enchantment_crucible_" + ClientPrizeTradeCache.getCrucibleLevelsPerBatch()
            ),
            ClientPrizeTradeCache.getCrucibleLevelsPerBatch()
        ));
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
                lootEntries.add(new LootTicketRecipe.LootEntry(new ItemStack(data.item()), data.chance()));
            }

            if (!lootEntries.isEmpty()) {
                recipes.add(new LootTicketRecipe(tableKey, lootEntries));
            }
        }

        recipes.sort(Comparator.comparing(a -> a.lootTable().location()));

        return recipes;
    }
}
