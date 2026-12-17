package com.leclowndu93150.loottickets.recipe;

import com.leclowndu93150.loottickets.registry.ModDataComponents;
import com.leclowndu93150.loottickets.registry.ModItems;
import com.leclowndu93150.loottickets.registry.ModRecipeSerializers;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Shapeless crafting recipe: 1x Glimmering Gelatin + 1x Loot Ticket or Spawner Ticket -> 2x identical Ticket.
 */
public class TicketDuplicationRecipe extends CustomRecipe {

    public TicketDuplicationRecipe(CraftingBookCategory category) {
        super(category);
    }

    private static boolean isDuplicatableTicket(ItemStack stack) {
        if (stack.is(ModItems.LOOT_TICKET.get())) {
            var data = stack.get(ModDataComponents.LOOT_TICKET_DATA.get());
            return data != null && com.leclowndu93150.loottickets.Config.isLootTableDuplicatable(data.lootTable().location());
        }
        if (stack.is(ModItems.SPAWNER_TICKET.get())) {
            var data = stack.get(ModDataComponents.SPAWNER_TICKET_DATA.get());
            return data != null && com.leclowndu93150.loottickets.Config.isSpawnerDuplicatable(data.entityType());
        }
        return false;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        boolean foundGelatin = false;
        boolean foundTicket = false;

        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.is(ModItems.GLIMMERING_GELATIN.get())) {
                if (foundGelatin) return false;
                foundGelatin = true;
            } else if (isDuplicatableTicket(stack)) {
                if (foundTicket) return false;
                foundTicket = true;
            } else {
                return false;
            }
        }

        return foundGelatin && foundTicket;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (isDuplicatableTicket(stack)) {
                return stack.copyWithCount(2);
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.TICKET_DUPLICATION.get();
    }
}
