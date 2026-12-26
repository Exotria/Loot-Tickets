package com.leclowndu93150.loottickets.compat.jei;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.item.LootTicketItem;
import com.leclowndu93150.loottickets.item.SpawnerTicketItem;
import com.leclowndu93150.loottickets.registry.ModBlocks;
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
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

import java.util.List;

public class TicketPrinterRecipeCategory implements IRecipeCategory<TicketPrinterRecipe> {

    public static final RecipeType<TicketPrinterRecipe> RECIPE_TYPE = RecipeType.create(
        LootTickets.MODID, "ticket_printer", TicketPrinterRecipe.class
    );

    private static final int CARD_WIDTH = 162;
    private static final int CARD_HEIGHT = 58;

    private final IDrawable background;
    private final IDrawable icon;
    private final IDrawableStatic slotDrawable;
    private final Component title;
    private final ItemStack printerDisplay = new ItemStack(ModBlocks.TICKET_PRINTER_ITEM.get());

    public TicketPrinterRecipeCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(CARD_WIDTH, CARD_HEIGHT);
        this.icon = guiHelper.createDrawableIngredient(VanillaTypes.ITEM_STACK,
            new ItemStack(ModBlocks.TICKET_PRINTER_ITEM.get()));
        this.slotDrawable = guiHelper.getSlotDrawable();
        this.title = Component.translatable("gui.loottickets.jei.ticket_printer");
    }

    @Override
    public RecipeType<TicketPrinterRecipe> getRecipeType() {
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
    public void setRecipe(IRecipeLayoutBuilder builder, TicketPrinterRecipe recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 18, 12)
            .setBackground(this.slotDrawable, -1, -1)
            .addItemStack(new ItemStack(ModItems.GLIMMERING_GELATIN.get(), Math.max(1, recipe.gelatinCost())));

        List<ItemStack> sampleOutputs = List.of(
            LootTicketItem.createTicketForTable(BuiltInLootTables.SIMPLE_DUNGEON),
            LootTicketItem.createTicketForTable(BuiltInLootTables.END_CITY_TREASURE),
            LootTicketItem.createTicketForTable(net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.LOOT_TABLE,
                ResourceLocation.withDefaultNamespace("entities/witch")
            )),
            SpawnerTicketItem.createTicket(ModItems.SPAWNER_TICKET.get(), ResourceLocation.withDefaultNamespace("blaze"))
        );

        builder.addSlot(RecipeIngredientRole.OUTPUT, 126, 12)
            .setBackground(this.slotDrawable, -1, -1)
            .addItemStacks(sampleOutputs)
            .addRichTooltipCallback((slotView, tooltip) ->
                tooltip.add(Component.translatable("gui.loottickets.jei.printer_output_hint")
                    .withStyle(ChatFormatting.AQUA))
            );
    }

    @Override
    public void draw(TicketPrinterRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;

        guiGraphics.renderFakeItem(printerDisplay, 73, 12);
        drawMiniArrow(guiGraphics, 46, 17);
        drawMiniArrow(guiGraphics, 100, 17);

        String costText = recipe.gelatinCost() + "x Gelatin -> 1 Ticket";
        int lw = font.width(costText);
        guiGraphics.drawString(font, costText, (CARD_WIDTH - lw) / 2, 32, 0x9933CC, false);

        String hint = Component.translatable("gui.loottickets.jei.printer_hopper_hint").getString();
        if (font.width(hint) > CARD_WIDTH - 8) {
            hint = font.plainSubstrByWidth(hint, CARD_WIDTH - 14) + "...";
        }
        int hw = font.width(hint);
        guiGraphics.drawString(font, hint, (CARD_WIDTH - hw) / 2, 44, 0x555555, false);
    }

    private static void drawMiniArrow(GuiGraphics guiGraphics, int x, int y) {
        guiGraphics.fill(x, y + 2, x + 12, y + 4, 0xFF606060);
        guiGraphics.fill(x + 9, y, x + 10, y + 6, 0xFF606060);
        guiGraphics.fill(x + 10, y + 1, x + 11, y + 5, 0xFF606060);
        guiGraphics.fill(x + 11, y + 2, x + 12, y + 4, 0xFF606060);
    }

    @Override
    public ResourceLocation getRegistryName(TicketPrinterRecipe recipe) {
        return recipe.getUid();
    }
}
