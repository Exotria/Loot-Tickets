package com.leclowndu93150.loottickets.compat.jei;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.item.LootTicketItem;
import com.leclowndu93150.loottickets.item.SpawnerTicketItem;
import com.leclowndu93150.loottickets.prize.PrizeTrade;
import com.leclowndu93150.loottickets.registry.ModItems;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.ArrayList;
import java.util.List;

public class PrizeTradeRecipeCategory implements IRecipeCategory<PrizeTradeRecipe> {

    public static final RecipeType<PrizeTradeRecipe> RECIPE_TYPE = RecipeType.create(
        LootTickets.MODID, "prize_exchange", PrizeTradeRecipe.class
    );

    private static final int CARD_WIDTH = 176;
    private static final int CARD_HEIGHT = 52;
    private static final int MAX_INPUT_SLOTS = 4;

    private static final List<ResourceLocation> SAMPLE_SPAWNERS = List.of(
        ResourceLocation.withDefaultNamespace("zombie"),
        ResourceLocation.withDefaultNamespace("skeleton"),
        ResourceLocation.withDefaultNamespace("spider"),
        ResourceLocation.withDefaultNamespace("cave_spider"),
        ResourceLocation.withDefaultNamespace("blaze"),
        ResourceLocation.withDefaultNamespace("silverfish"),
        ResourceLocation.withDefaultNamespace("magma_cube")
    );

    private static final List<ResourceKey<LootTable>> SAMPLE_LOOT_TABLES = List.of(
        BuiltInLootTables.SIMPLE_DUNGEON,
        BuiltInLootTables.ABANDONED_MINESHAFT,
        BuiltInLootTables.DESERT_PYRAMID,
        BuiltInLootTables.STRONGHOLD_CORRIDOR,
        BuiltInLootTables.BURIED_TREASURE,
        BuiltInLootTables.SHIPWRECK_TREASURE,
        BuiltInLootTables.SHIPWRECK_SUPPLY,
        BuiltInLootTables.SHIPWRECK_MAP,
        BuiltInLootTables.NETHER_BRIDGE,
        BuiltInLootTables.BASTION_TREASURE,
        BuiltInLootTables.BASTION_OTHER,
        BuiltInLootTables.BASTION_BRIDGE,
        BuiltInLootTables.BASTION_HOGLIN_STABLE,
        BuiltInLootTables.END_CITY_TREASURE,
        BuiltInLootTables.ANCIENT_CITY,
        BuiltInLootTables.ANCIENT_CITY_ICE_BOX,
        ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.withDefaultNamespace("entities/witch")),
        ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.withDefaultNamespace("entities/ghast")),
        ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.withDefaultNamespace("entities/enderman")),
        ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.withDefaultNamespace("entities/cow")),
        ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.withDefaultNamespace("entities/cat")),
        ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.withDefaultNamespace("entities/wandering_trader"))
    );

    private final IDrawable background;
    private final IDrawable icon;
    private final IDrawableStatic slotDrawable;
    private final Component title;

    public PrizeTradeRecipeCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(CARD_WIDTH, CARD_HEIGHT);
        this.icon = guiHelper.createDrawableIngredient(
            VanillaTypes.ITEM_STACK,
            new ItemStack(com.leclowndu93150.loottickets.registry.ModBlocks.PRIZE_COUNTER_ITEM.get())
        );
        this.slotDrawable = guiHelper.getSlotDrawable();
        this.title = Component.translatable("gui.loottickets.jei.prize_exchange");
    }

    @Override
    public RecipeType<PrizeTradeRecipe> getRecipeType() {
        return RECIPE_TYPE;
    }

    @Override
    public Component getTitle() {
        return title;
    }

    @Override
    public int getWidth() {
        return CARD_WIDTH;
    }

    @Override
    public int getHeight() {
        return CARD_HEIGHT;
    }

    @Override
    public IDrawable getBackground() {
        return background;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, PrizeTradeRecipe recipe, IFocusGroup focuses) {
        PrizeTrade trade = recipe.trade();
        List<PrizeTrade.TicketCost> costs = trade.costs();
        int shownInputs = Math.min(MAX_INPUT_SLOTS, costs.size());

        for (int i = 0; i < shownInputs; i++) {
            PrizeTrade.TicketCost cost = costs.get(i);
            int slotX = 8 + i * 22;
            int slotY = 10;

            List<ItemStack> ingredients = buildCostIngredients(cost);
            var slot = builder.addSlot(RecipeIngredientRole.INPUT, slotX, slotY)
                .setBackground(this.slotDrawable, -1, -1)
                .addItemStacks(ingredients);

            slot.addRichTooltipCallback((slotView, tooltip) -> {
                tooltip.add(Component.literal(cost.count() + "x ")
                    .withStyle(ChatFormatting.GOLD)
                    .append(cost.getDisplayName().copy().withStyle(ChatFormatting.GOLD)));
                if (cost.isWildcard()) {
                    tooltip.add(Component.translatable("gui.loottickets.jei.prize_wildcard_hint")
                        .withStyle(ChatFormatting.YELLOW));
                }
            });
        }

        ItemStack outputStack = resolveOutputStack(trade);
        if (!outputStack.isEmpty()) {
            var outSlot = builder.addSlot(RecipeIngredientRole.OUTPUT, 148, 10)
                .setBackground(this.slotDrawable, -1, -1)
                .addItemStack(outputStack);
            if (trade.isPreviewOnly()) {
                outSlot.addRichTooltipCallback((slotView, tooltip) -> {
                    switch (trade.output().type()) {
                        case MOB_SPAWNER_TICKET_PREVIEW -> {
                            int costCount = trade.costs().isEmpty() ? 64 : trade.costs().get(0).count();
                            tooltip.add(Component.translatable("gui.loottickets.prizes.mob_spawner_preview.cost", costCount)
                                .withStyle(ChatFormatting.LIGHT_PURPLE));
                            tooltip.add(Component.translatable("gui.loottickets.prizes.mob_spawner_preview.hint")
                                .withStyle(ChatFormatting.GRAY));
                        }
                        case STRUCTURE_BLOCK_BAG_PREVIEW -> {
                            tooltip.add(Component.translatable("gui.loottickets.prizes.structure_bag_preview.cost")
                                .withStyle(ChatFormatting.AQUA));
                            tooltip.add(Component.translatable("gui.loottickets.prizes.structure_bag_preview.hint")
                                .withStyle(ChatFormatting.GRAY));
                        }
                        default -> {
                            int costCount = trade.costs().isEmpty() ? 4 : trade.costs().get(0).count();
                            tooltip.add(Component.translatable("gui.loottickets.prizes.spawner_preview.cost", costCount)
                                .withStyle(ChatFormatting.LIGHT_PURPLE));
                            tooltip.add(Component.translatable("gui.loottickets.prizes.spawner_preview.hint")
                                .withStyle(ChatFormatting.GRAY));
                        }
                    }
                });
            }
        }
    }

    private static ItemStack resolveOutputStack(PrizeTrade trade) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            return trade.createOutputStack(mc.level.registryAccess());
        }
        PrizeTrade.PrizeOutput out = trade.output();
        if (out.type() == PrizeTrade.OutputType.ITEM) {
            Item item = BuiltInRegistries.ITEM.getOptional(out.targetId()).orElse(Items.AIR);
            if (item != Items.AIR) {
                return new ItemStack(item, Math.min(out.amount(), item.getDefaultMaxStackSize()));
            }
        } else if (out.type() == PrizeTrade.OutputType.SPAWNER_PREVIEW || out.type() == PrizeTrade.OutputType.SPAWNER) {
            return new ItemStack(Items.SPAWNER, 1);
        } else if (out.type() == PrizeTrade.OutputType.MOB_SPAWNER_TICKET_PREVIEW || out.type() == PrizeTrade.OutputType.SPAWNER_TICKET) {
            return SpawnerTicketItem.createTicket(ModItems.SPAWNER_TICKET.get(), out.targetId(), 1);
        } else if (out.type() == PrizeTrade.OutputType.STRUCTURE_BLOCK_BAG_PREVIEW) {
            return new ItemStack(ModItems.STRUCTURE_BLOCK_BAG.get(), 1);
        } else if (out.type() == PrizeTrade.OutputType.STRUCTURE_BLOCK_BAG) {
            return com.leclowndu93150.loottickets.item.StructureBlockBagItem.createForStructure(out.targetId());
        } else if (out.type() == PrizeTrade.OutputType.SUNGLASSES_UPGRADE) {
            ItemStack preview = new ItemStack(com.leclowndu93150.loottickets.registry.ModItems.CHILLED_SUNGLASSES.get());
            com.leclowndu93150.loottickets.item.ChilledSunglassesItem.setUpgrades(
                preview,
                com.leclowndu93150.loottickets.component.SunglassesUpgrades.EMPTY.withUpgrade(out.targetId())
            );
            return preview;
        } else if (out.type() == PrizeTrade.OutputType.WAND_UPGRADE) {
            ItemStack preview = new ItemStack(ModItems.TICKET_EXTRACTOR.get());
            com.leclowndu93150.loottickets.item.TicketExtractorItem.setUpgrades(
                preview,
                com.leclowndu93150.loottickets.component.WandUpgrades.EMPTY.withUpgrade(out.targetId())
            );
            return preview;
        }
        return ItemStack.EMPTY;
    }

    private static List<ItemStack> buildCostIngredients(PrizeTrade.TicketCost cost) {
        int displayCount = Math.min(64, Math.max(1, cost.count()));
        if (cost.ticketKind() == PrizeTrade.TicketKind.ITEM) {
            return List.of(cost.createDisplayStack());
        }

        if (cost.ticketKind() == PrizeTrade.TicketKind.SPAWNER) {
            if (cost.matchType() == PrizeTrade.MatchType.EXACT) {
                ResourceLocation entityId = ResourceLocation.fromNamespaceAndPath(cost.namespace(), cost.pathPattern());
                return List.of(SpawnerTicketItem.createTicket(ModItems.SPAWNER_TICKET.get(), entityId, displayCount));
            }
            List<ItemStack> spawners = new ArrayList<>();
            for (ResourceLocation entityId : SAMPLE_SPAWNERS) {
                if (cost.matches(entityId)) {
                    spawners.add(SpawnerTicketItem.createTicket(ModItems.SPAWNER_TICKET.get(), entityId, displayCount));
                }
            }
            return spawners.isEmpty() ? List.of(cost.createDisplayStack()) : spawners;
        }

        // LOOT tickets
        if (cost.matchType() == PrizeTrade.MatchType.EXACT) {
            return List.of(cost.createDisplayStack());
        }
        List<ItemStack> tickets = new ArrayList<>();
        for (ResourceKey<LootTable> tableKey : SAMPLE_LOOT_TABLES) {
            if (cost.matches(tableKey.location())) {
                ItemStack stack = LootTicketItem.createTicket(ModItems.LOOT_TICKET.get(), tableKey);
                stack.setCount(displayCount);
                tickets.add(stack);
            }
        }
        return tickets.isEmpty() ? List.of(cost.createDisplayStack()) : tickets;
    }

    @Override
    public void draw(PrizeTradeRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        PrizeTrade trade = recipe.trade();

        int costsShown = Math.min(MAX_INPUT_SLOTS, trade.costs().size());
        if (trade.costs().size() > MAX_INPUT_SLOTS) {
            guiGraphics.drawString(font, "+", 8 + MAX_INPUT_SLOTS * 22 - 3, 14, 0x555555, false);
        }

        // Clean centered arrow between inputs and output
        int arrowX = Math.max(96, 10 + costsShown * 22 + 12);
        arrowX = Math.min(arrowX, 124);
        guiGraphics.fill(arrowX, 17, arrowX + 12, 19, 0xFF606060);
        guiGraphics.fill(arrowX + 9, 14, arrowX + 10, 22, 0xFF606060);
        guiGraphics.fill(arrowX + 10, 15, arrowX + 11, 21, 0xFF606060);
        guiGraphics.fill(arrowX + 11, 16, arrowX + 12, 20, 0xFF606060);

        Component subtitle;
        int subtitleColor;
        if (trade.isPreviewOnly()) {
            subtitle = switch (trade.output().type()) {
                case MOB_SPAWNER_TICKET_PREVIEW -> Component.translatable("gui.loottickets.prizes.mob_spawner_preview.title");
                case STRUCTURE_BLOCK_BAG_PREVIEW -> Component.translatable("gui.loottickets.prizes.structure_bag_preview.title");
                default -> Component.translatable("gui.loottickets.prizes.spawner_preview.title");
            };
            subtitleColor = trade.output().type() == PrizeTrade.OutputType.STRUCTURE_BLOCK_BAG_PREVIEW ? 0x2B7A78 : 0x7A49A5;
        } else if (trade.output().type() == PrizeTrade.OutputType.WAND_UPGRADE) {
            subtitle = Component.translatable("gui.loottickets.jei.wand_upgrade_hint");
            subtitleColor = 0x2C6FB8;
        } else if (trade.output().type() == PrizeTrade.OutputType.SUNGLASSES_UPGRADE) {
            subtitle = Component.translatable("gui.loottickets.jei.sunglasses_upgrade_hint");
            subtitleColor = 0x0E7E8A;
        } else if (trade.hasWildcardCost()) {
            subtitle = Component.translatable("gui.loottickets.jei.prize_wildcard_hint");
            subtitleColor = 0x8F6200;
        } else {
            subtitle = Component.translatable("container.loottickets.prize_counter");
            subtitleColor = 0x555555;
        }

        String text = subtitle.getString();
        if (font.width(text) > CARD_WIDTH - 8) {
            text = font.plainSubstrByWidth(text, CARD_WIDTH - 14) + "...";
        }
        int tx = (CARD_WIDTH - font.width(text)) / 2;
        guiGraphics.drawString(font, text, tx, 36, subtitleColor, false);
    }

    @Override
    public ResourceLocation getRegistryName(PrizeTradeRecipe recipe) {
        return recipe.getUid();
    }
}
