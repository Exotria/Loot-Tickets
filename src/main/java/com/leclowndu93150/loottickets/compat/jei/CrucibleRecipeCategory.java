package com.leclowndu93150.loottickets.compat.jei;

import com.leclowndu93150.loottickets.LootTickets;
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
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.ArrayList;
import java.util.List;

public class CrucibleRecipeCategory implements IRecipeCategory<CrucibleRecipe> {

    public static final RecipeType<CrucibleRecipe> RECIPE_TYPE = RecipeType.create(
        LootTickets.MODID, "enchantment_crucible", CrucibleRecipe.class
    );

    private static final int CARD_WIDTH = 162;
    private static final int CARD_HEIGHT = 58;

    private final IDrawable background;
    private final IDrawable icon;
    private final IDrawableStatic slotDrawable;
    private final Component title;
    private final ItemStack crucibleDisplay = new ItemStack(ModBlocks.ENCHANTMENT_CRUCIBLE_ITEM.get());

    public CrucibleRecipeCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(CARD_WIDTH, CARD_HEIGHT);
        this.icon = guiHelper.createDrawableIngredient(VanillaTypes.ITEM_STACK,
            new ItemStack(ModBlocks.ENCHANTMENT_CRUCIBLE_ITEM.get()));
        this.slotDrawable = guiHelper.getSlotDrawable();
        this.title = Component.translatable("gui.loottickets.jei.enchantment_crucible");
    }

    @Override
    public RecipeType<CrucibleRecipe> getRecipeType() {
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
    public void setRecipe(IRecipeLayoutBuilder builder, CrucibleRecipe recipe, IFocusGroup focuses) {
        List<ItemStack> sampleInputs = recipe.isCurseRecipe()
            ? buildSampleCurseInputs()
            : buildSampleEnchantedInputs();

        String hintKey = recipe.isCurseRecipe()
            ? "gui.loottickets.jei.crucible_curse_input_hint"
            : "gui.loottickets.jei.crucible_input_hint";

        builder.addSlot(RecipeIngredientRole.INPUT, 18, 12)
            .setBackground(this.slotDrawable, -1, -1)
            .addItemStacks(sampleInputs)
            .addRichTooltipCallback((slotView, tooltip) ->
                tooltip.add(Component.translatable(hintKey)
                    .withStyle(recipe.isCurseRecipe() ? ChatFormatting.DARK_PURPLE : ChatFormatting.YELLOW))
            );

        ItemStack outputStack = recipe.isCurseRecipe()
            ? new ItemStack(ModItems.CURSED_SODA.get())
            : new ItemStack(ModItems.GLIMMERING_GELATIN.get());

        builder.addSlot(RecipeIngredientRole.OUTPUT, 126, 12)
            .setBackground(this.slotDrawable, -1, -1)
            .addItemStack(outputStack);
    }

    private static List<ItemStack> buildSampleEnchantedInputs() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return List.of(new ItemStack(Items.ENCHANTED_BOOK));
        }
        var lookupOpt = mc.level.registryAccess().lookup(Registries.ENCHANTMENT);
        if (lookupOpt.isEmpty()) {
            return List.of(new ItemStack(Items.ENCHANTED_BOOK));
        }
        var registry = lookupOpt.get();
        List<ItemStack> samples = new ArrayList<>();

        addEnchantedBook(samples, registry, Enchantments.MENDING, 1);
        addEnchantedBook(samples, registry, Enchantments.SHARPNESS, 5);
        addEnchantedItem(samples, registry, new ItemStack(Items.IRON_PICKAXE), Enchantments.EFFICIENCY, 4);
        addEnchantedBook(samples, registry, Enchantments.PROTECTION, 4);
        addEnchantedItem(samples, registry, new ItemStack(Items.DIAMOND_SWORD), Enchantments.UNBREAKING, 3);

        if (samples.isEmpty()) {
            samples.add(new ItemStack(Items.ENCHANTED_BOOK));
        }
        return samples;
    }

    private static List<ItemStack> buildSampleCurseInputs() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return List.of(new ItemStack(Items.ENCHANTED_BOOK));
        }
        var lookupOpt = mc.level.registryAccess().lookup(Registries.ENCHANTMENT);
        if (lookupOpt.isEmpty()) {
            return List.of(new ItemStack(Items.ENCHANTED_BOOK));
        }
        var registry = lookupOpt.get();
        List<ItemStack> samples = new ArrayList<>();

        addEnchantedBook(samples, registry, Enchantments.VANISHING_CURSE, 1);
        addEnchantedBook(samples, registry, Enchantments.BINDING_CURSE, 1);
        addEnchantedItem(samples, registry, new ItemStack(Items.GOLDEN_HELMET), Enchantments.BINDING_CURSE, 1);
        addEnchantedItem(samples, registry, new ItemStack(Items.IRON_SWORD), Enchantments.VANISHING_CURSE, 1);

        if (samples.isEmpty()) {
            samples.add(new ItemStack(Items.ENCHANTED_BOOK));
        }
        return samples;
    }

    private static void addEnchantedBook(
        List<ItemStack> target,
        net.minecraft.core.HolderLookup.RegistryLookup<Enchantment> registry,
        ResourceKey<Enchantment> key,
        int level
    ) {
        registry.get(key).ifPresent(holder ->
            target.add(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(holder, level)))
        );
    }

    private static void addEnchantedItem(
        List<ItemStack> target,
        net.minecraft.core.HolderLookup.RegistryLookup<Enchantment> registry,
        ItemStack base,
        ResourceKey<Enchantment> key,
        int level
    ) {
        registry.get(key).ifPresent(holder -> {
            base.enchant(holder, level);
            target.add(base);
        });
    }

    @Override
    public void draw(CrucibleRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;

        // Center Crucible icon flanked by small arrows
        guiGraphics.renderFakeItem(crucibleDisplay, 73, 12);
        drawMiniArrow(guiGraphics, 46, 17);
        drawMiniArrow(guiGraphics, 100, 17);

        String costText = recipe.isCurseRecipe()
            ? recipe.amountRequired() + " curses"
            : recipe.amountRequired() + " essence";
        int costColor = recipe.isCurseRecipe() ? 0x6A1B9A : 0x9933CC;
        int lw = font.width(costText);
        guiGraphics.drawString(font, costText, (CARD_WIDTH - lw) / 2, 32, costColor, false);

        String hopperHint = Component.translatable("gui.loottickets.jei.crucible_hopper_hint").getString();
        if (font.width(hopperHint) > CARD_WIDTH - 8) {
            hopperHint = font.plainSubstrByWidth(hopperHint, CARD_WIDTH - 14) + "...";
        }
        int hw = font.width(hopperHint);
        guiGraphics.drawString(font, hopperHint, (CARD_WIDTH - hw) / 2, 44, 0x555555, false);
    }

    private static void drawMiniArrow(GuiGraphics guiGraphics, int x, int y) {
        guiGraphics.fill(x, y + 2, x + 12, y + 4, 0xFF606060);
        guiGraphics.fill(x + 9, y, x + 10, y + 6, 0xFF606060);
        guiGraphics.fill(x + 10, y + 1, x + 11, y + 5, 0xFF606060);
        guiGraphics.fill(x + 11, y + 2, x + 12, y + 4, 0xFF606060);
    }

    @Override
    public ResourceLocation getRegistryName(CrucibleRecipe recipe) {
        return recipe.getUid();
    }
}
