package com.leclowndu93150.loottickets.compat.jei;

import net.minecraft.resources.ResourceLocation;

/**
 * JEI recipe wrapper showing Enchantment Crucible distillation into Glimmering Gelatin (Essence)
 * or Can of Cursed Soda (Curses).
 */
public record CrucibleRecipe(ResourceLocation uid, int amountRequired, boolean isCurseRecipe) {

    public ResourceLocation getUid() {
        return uid;
    }
}
