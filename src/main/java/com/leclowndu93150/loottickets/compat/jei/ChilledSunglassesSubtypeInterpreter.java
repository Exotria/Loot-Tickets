package com.leclowndu93150.loottickets.compat.jei;

import com.leclowndu93150.loottickets.component.SunglassesUpgrades;
import com.leclowndu93150.loottickets.item.ChilledSunglassesItem;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Distinguishes upgraded Chilled Sunglasses variants in JEI so each single-upgraded
 * pair appears separately in the JEI sidebar and links directly to its upgrade recipe.
 */
public class ChilledSunglassesSubtypeInterpreter implements ISubtypeInterpreter<ItemStack> {

    public static final ChilledSunglassesSubtypeInterpreter INSTANCE = new ChilledSunglassesSubtypeInterpreter();

    private ChilledSunglassesSubtypeInterpreter() {}

    @Override
    @Nullable
    public Object getSubtypeData(ItemStack ingredient, UidContext context) {
        SunglassesUpgrades upgrades = ChilledSunglassesItem.getUpgrades(ingredient);
        return upgrades.hasAny() ? upgrades.withToggles(true, true, true, false, true, true, false) : null;
    }

    @Override
    public String getLegacyStringSubtypeInfo(ItemStack ingredient, UidContext context) {
        SunglassesUpgrades u = ChilledSunglassesItem.getUpgrades(ingredient);
        if (!u.hasAny()) {
            return "";
        }
        return (u.blindnessImmunity() ? "B" : "")
            + (u.gogglesOfRevealing() ? "G" : "")
            + (u.clearUnderwater() ? "W" : "")
            + (u.clearLava() ? "L" : "")
            + (u.mobOutlines() ? "M" : "")
            + (u.chestVision() ? "C" : "")
            + (u.structureSight() ? "S" : "")
            + (u.trailVision() ? "T" : "");
    }
}
