package com.leclowndu93150.loottickets.registry;

import com.leclowndu93150.loottickets.LootTickets;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;

public class ModEnchantments {

    public static final ResourceKey<Enchantment> TICKET_EXTRACTION = ResourceKey.create(
        Registries.ENCHANTMENT,
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "ticket_extraction")
    );

    public static final ResourceKey<Enchantment> MOB_TICKET_EXTRACTION = ResourceKey.create(
        Registries.ENCHANTMENT,
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "mob_ticket_extraction")
    );

    public static boolean hasTicketExtraction(ItemStack stack, Level level) {
        return hasEnchantment(stack, level, TICKET_EXTRACTION);
    }

    public static boolean hasMobTicketExtraction(ItemStack stack, Level level) {
        return hasEnchantment(stack, level, MOB_TICKET_EXTRACTION);
    }

    private static boolean hasEnchantment(ItemStack stack, Level level, ResourceKey<Enchantment> key) {
        if (stack == null || stack.isEmpty() || level == null) {
            return false;
        }
        return level.registryAccess()
            .lookup(Registries.ENCHANTMENT)
            .flatMap(registry -> registry.get(key))
            .map(holder -> stack.getEnchantmentLevel(holder) > 0)
            .orElse(false);
    }
}
