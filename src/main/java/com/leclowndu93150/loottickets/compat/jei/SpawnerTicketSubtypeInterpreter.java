package com.leclowndu93150.loottickets.compat.jei;

import com.leclowndu93150.loottickets.component.SpawnerTicketData;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class SpawnerTicketSubtypeInterpreter implements ISubtypeInterpreter<ItemStack> {

    public static final SpawnerTicketSubtypeInterpreter INSTANCE = new SpawnerTicketSubtypeInterpreter();

    private SpawnerTicketSubtypeInterpreter() {}

    @Override
    @Nullable
    public Object getSubtypeData(ItemStack ingredient, UidContext context) {
        SpawnerTicketData data = ingredient.get(ModDataComponents.SPAWNER_TICKET_DATA.get());
        if (data != null) {
            return data.entityType().toString();
        }
        return null;
    }

    @Override
    public String getLegacyStringSubtypeInfo(ItemStack ingredient, UidContext context) {
        SpawnerTicketData data = ingredient.get(ModDataComponents.SPAWNER_TICKET_DATA.get());
        if (data != null) {
            return data.entityType().toString();
        }
        return "";
    }
}
