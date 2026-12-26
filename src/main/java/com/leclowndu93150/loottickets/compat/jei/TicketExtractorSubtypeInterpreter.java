package com.leclowndu93150.loottickets.compat.jei;

import com.leclowndu93150.loottickets.component.WandUpgrades;
import com.leclowndu93150.loottickets.item.TicketExtractorItem;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Distinguishes upgraded Ticket Wand variants in JEI so each upgrade recipe's output
 * preview appears cleanly without collapsing onto the base wand.
 */
public class TicketExtractorSubtypeInterpreter implements ISubtypeInterpreter<ItemStack> {

    public static final TicketExtractorSubtypeInterpreter INSTANCE = new TicketExtractorSubtypeInterpreter();

    private TicketExtractorSubtypeInterpreter() {}

    @Override
    @Nullable
    public Object getSubtypeData(ItemStack ingredient, UidContext context) {
        WandUpgrades u = TicketExtractorItem.getUpgrades(ingredient);
        return u.hasAnyUpgrade() ? u.withSettings(WandUpgrades.WandMode.NONE, true, true, true, true) : null;
    }

    @Override
    public String getLegacyStringSubtypeInfo(ItemStack ingredient, UidContext context) {
        WandUpgrades u = TicketExtractorItem.getUpgrades(ingredient);
        if (!u.hasAnyUpgrade()) {
            return "";
        }
        return "w" + u.withSettings(WandUpgrades.WandMode.NONE, true, true, true, true).toFlags() + "_t" + u.toolTier();
    }
}
