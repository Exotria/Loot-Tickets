package com.leclowndu93150.loottickets.compat.jei;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.item.LootTicketItem;
import com.leclowndu93150.loottickets.network.ClientLootTableCache;
import com.leclowndu93150.loottickets.registry.ModBlocks;
import com.leclowndu93150.loottickets.registry.ModItems;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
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
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

public class LootTicketRecipeCategory implements IRecipeCategory<LootTicketRecipe> {

    public static final RecipeType<LootTicketRecipe> RECIPE_TYPE = RecipeType.create(
        LootTickets.MODID, "loot_ticket", LootTicketRecipe.class
    );

    private final IDrawable background;
    private final IDrawable icon;
    private final Component title;
    private static final int CARD_WIDTH = 170;
    private static final int CARD_HEIGHT = 138;
    private static final int MAX_TEXT_WIDTH = CARD_WIDTH - 8;
    private static final int SLOTS_PER_PAGE = 54;
    private static final int ITEMS_PER_ROW = 9;
    private static final int MAX_TOOLTIP_STRUCTURES = 10;

    public LootTicketRecipeCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(CARD_WIDTH, CARD_HEIGHT);
        this.icon = guiHelper.createDrawableIngredient(VanillaTypes.ITEM_STACK,
            new ItemStack(ModBlocks.REDEMPTION_CENTER_ITEM.get()));
        this.title = Component.translatable("gui.loottickets.jei.loot_ticket");
    }

    @Override
    public RecipeType<LootTicketRecipe> getRecipeType() {
        return RECIPE_TYPE;
    }

    @Override
    public Component getTitle() {
        return title;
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
    public void setRecipe(IRecipeLayoutBuilder builder, LootTicketRecipe recipe, IFocusGroup focuses) {
        ItemStack ticketStack = LootTicketItem.createTicket(ModItems.LOOT_TICKET.get(), recipe.lootTable());
        builder.addInvisibleIngredients(RecipeIngredientRole.INPUT).addItemStack(ticketStack);

        List<LootTicketRecipe.LootEntry> entries = recipe.entries();

        int x = 8;
        int y = 30;
        int slotIndex = 0;

        for (int i = 0; i < Math.min(SLOTS_PER_PAGE, entries.size()); i++) {
            int startIndex = i;

            List<ItemStack> cyclableStacks = new ArrayList<>();
            for (int j = startIndex; j < entries.size(); j += SLOTS_PER_PAGE) {
                cyclableStacks.add(entries.get(j).stack());
            }

            builder.addSlot(RecipeIngredientRole.OUTPUT, x, y)
                .addItemStacks(cyclableStacks)
                .addTooltipCallback((recipeSlotView, tooltip) -> {
                    long currentTime = System.currentTimeMillis() / 1000;
                    int cycleIndex = (int) (currentTime % (entries.size() / SLOTS_PER_PAGE + 1));
                    int actualIndex = startIndex + (cycleIndex * SLOTS_PER_PAGE);

                    if (actualIndex < entries.size()) {
                        LootTicketRecipe.LootEntry entry = entries.get(actualIndex);
                        float percent = entry.chance() * 100;
                        String chanceText;
                        if (percent >= 1) {
                            chanceText = String.format("%.0f%%", percent);
                        } else {
                            chanceText = String.format("%.1f%%", percent);
                        }
                        tooltip.add(Component.literal("Chance: " + chanceText)
                            .withStyle(ChatFormatting.YELLOW));
                    }
                });

            x += 18;
            slotIndex++;
            if (slotIndex % ITEMS_PER_ROW == 0) {
                x = 8;
                y += 18;
            }
        }
    }

    @Override
    public void draw(LootTicketRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        ResourceLocation tableLoc = recipe.lootTable().location();

        String titleText = truncate(font, LootTicketItem.formatLootTablePath(tableLoc), MAX_TEXT_WIDTH);
        int titleX = (CARD_WIDTH - font.width(titleText)) / 2;
        guiGraphics.drawString(font, titleText, titleX, 3, 0x404040, false);

        List<String> structures = getFormattedStructures(tableLoc);
        String subtitleText;
        int subtitleColor;
        if (!structures.isEmpty()) {
            subtitleText = formatSubtitle(font, structures);
            subtitleColor = 0x285B6B;
        } else {
            subtitleText = truncate(font, getModDisplayName(tableLoc.getNamespace()), MAX_TEXT_WIDTH);
            subtitleColor = 0x666666;
        }

        int subtitleX = (CARD_WIDTH - font.width(subtitleText)) / 2;
        guiGraphics.drawString(font, subtitleText, subtitleX, 15, subtitleColor, false);
    }

    @Override
    public List<Component> getTooltipStrings(LootTicketRecipe recipe, IRecipeSlotsView recipeSlotsView, double mouseX, double mouseY) {
        if (mouseX >= 4 && mouseX <= CARD_WIDTH - 4 && mouseY >= 2 && mouseY <= 26) {
            ResourceLocation tableLoc = recipe.lootTable().location();
            String modName = getModDisplayName(tableLoc.getNamespace());

            List<Component> tooltip = new ArrayList<>();
            tooltip.add(Component.literal(modName).withStyle(ChatFormatting.BLUE));

            List<String> structures = getFormattedStructures(tableLoc);
            if (!structures.isEmpty()) {
                tooltip.add(Component.translatable("gui.loottickets.jei.structures_header")
                    .withStyle(ChatFormatting.GOLD));
                int shown = Math.min(structures.size(), MAX_TOOLTIP_STRUCTURES);
                for (int i = 0; i < shown; i++) {
                    tooltip.add(Component.literal(" \u2022 " + structures.get(i))
                        .withStyle(ChatFormatting.AQUA));
                }
                if (structures.size() > MAX_TOOLTIP_STRUCTURES) {
                    tooltip.add(Component.translatable(
                        "gui.loottickets.jei.structures_more",
                        structures.size() - MAX_TOOLTIP_STRUCTURES
                    ).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
                }
            }

            tooltip.add(Component.literal(tableLoc.toString()).withStyle(ChatFormatting.GRAY));
            return tooltip;
        }

        return List.of();
    }

    @Override
    public ResourceLocation getRegistryName(LootTicketRecipe recipe) {
        return recipe.getUid();
    }

    private static List<String> getFormattedStructures(ResourceLocation lootTable) {
        List<String> raw = ClientLootTableCache.getStructures(lootTable);
        if (raw.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<String> formatted = new LinkedHashSet<>();
        for (String entry : raw) {
            formatted.add(formatStructureEntry(entry));
        }
        return new ArrayList<>(formatted);
    }

    private static String formatStructureEntry(String entry) {
        int colon = entry.indexOf(':');
        if (colon < 0) {
            return entry;
        }
        String ns = entry.substring(0, colon);
        String path = entry.substring(colon + 1);

        String directKey = "structure." + ns + "." + path;
        if (I18n.exists(directKey)) {
            return I18n.get(directKey);
        }
        String dottedKey = "structure." + ns + "." + path.replace('/', '.');
        if (I18n.exists(dottedKey)) {
            return I18n.get(dottedKey);
        }

        String[] segments = path.split("/");
        StringBuilder result = new StringBuilder();
        for (int s = 0; s < segments.length; s++) {
            if (s > 0) {
                result.append(" - ");
            }
            String[] words = segments[s].split("_");
            boolean firstWord = true;
            for (String word : words) {
                if (word.isEmpty()) continue;
                if (!firstWord) {
                    result.append(' ');
                }
                firstWord = false;
                result.append(Character.toUpperCase(word.charAt(0)));
                if (word.length() > 1) {
                    result.append(word.substring(1));
                }
            }
        }
        return result.toString();
    }

    private static String formatSubtitle(Font font, List<String> structures) {
        String prefix = Component.translatable("gui.loottickets.jei.found_in_prefix").getString();
        if (structures.size() == 1) {
            return truncate(font, prefix + structures.get(0), MAX_TEXT_WIDTH);
        }

        String allJoined = prefix + String.join(", ", structures);
        if (font.width(allJoined) <= MAX_TEXT_WIDTH) {
            return allJoined;
        }

        String suffix = " (+" + (structures.size() - 1) + ")";
        int availableForFirst = MAX_TEXT_WIDTH - font.width(prefix) - font.width(suffix);
        if (availableForFirst > 20) {
            String first = truncate(font, structures.get(0), availableForFirst);
            return prefix + first + suffix;
        }
        return truncate(font, prefix + structures.get(0), MAX_TEXT_WIDTH);
    }

    private static String truncate(Font font, String text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int ellipsisWidth = font.width(ellipsis);
        return font.plainSubstrByWidth(text, Math.max(0, maxWidth - ellipsisWidth)) + ellipsis;
    }

    private static String getModDisplayName(String namespace) {
        return ModList.get().getModContainerById(namespace)
            .map(container -> container.getModInfo().getDisplayName())
            .orElse(namespace);
    }
}
