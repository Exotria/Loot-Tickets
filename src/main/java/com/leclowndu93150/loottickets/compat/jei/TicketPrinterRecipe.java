package com.leclowndu93150.loottickets.compat.jei;

import net.minecraft.resources.ResourceLocation;

/**
 * JEI recipe wrapper showing Ticket Printer duplication of unlocked Catalog blueprints
 * using Glimmering Gelatin.
 */
public record TicketPrinterRecipe(ResourceLocation uid, int gelatinCost) {

    public ResourceLocation getUid() {
        return uid;
    }
}
