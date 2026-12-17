package com.leclowndu93150.loottickets.compat.jei;

import com.leclowndu93150.loottickets.prize.PrizeTrade;
import net.minecraft.resources.ResourceLocation;

/**
 * JEI recipe wrapper for a Redemption Center Prize Exchange trade.
 */
public record PrizeTradeRecipe(ResourceLocation uid, PrizeTrade trade) {

    public ResourceLocation getUid() {
        return uid;
    }
}
