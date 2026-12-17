package com.leclowndu93150.loottickets.registry;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.recipe.SunglassesUpgradeRecipe;
import com.leclowndu93150.loottickets.recipe.TicketDuplicationRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModRecipeSerializers {

    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
        DeferredRegister.create(Registries.RECIPE_SERIALIZER, LootTickets.MODID);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<TicketDuplicationRecipe>> TICKET_DUPLICATION =
        RECIPE_SERIALIZERS.register("ticket_duplication", () -> new SimpleCraftingRecipeSerializer<>(TicketDuplicationRecipe::new));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<SunglassesUpgradeRecipe>> SUNGLASSES_UPGRADE =
        RECIPE_SERIALIZERS.register("sunglasses_upgrade", () -> new SimpleCraftingRecipeSerializer<>(SunglassesUpgradeRecipe::new));
}
