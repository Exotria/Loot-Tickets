package com.leclowndu93150.loottickets.compat.jei;

import net.minecraft.resources.ResourceLocation;

/**
 * JEI recipe wrapper showing Enchantment Crucible enchantment-level smelting into Glimmering Gelatin.
 */
public record CrucibleRecipe(ResourceLocation uid, int levelsRequired) {

    public ResourceLocation getUid() {
        return uid;
    }
}
