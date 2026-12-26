package com.leclowndu93150.loottickets.registry;

import com.leclowndu93150.loottickets.LootTickets;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModCreativeTabs {

    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, LootTickets.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> LOOT_TICKETS_TAB =
        CREATIVE_MODE_TABS.register("loot_tickets_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.loottickets"))
            .withTabsBefore(CreativeModeTabs.COMBAT)
            .icon(() -> ModItems.LOOT_TICKET.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                output.accept(ModItems.TICKET_EXTRACTOR.get());
                output.accept(com.leclowndu93150.loottickets.item.CreativeMaximizerItem.createMaxedWand());
                output.accept(ModItems.CREATIVE_MAXIMIZER.get());
                output.accept(ModItems.LOOT_TICKET.get());
                output.accept(ModItems.MOB_TICKET.get());
                output.accept(ModItems.SPAWNER_TICKET.get());
                output.accept(ModItems.TICKET_BAG.get());
                output.accept(ModItems.ENDLESS_GLOWBERRY_TORCH.get());
                output.accept(ModItems.GLOW_MARKER.get());
                output.accept(ModItems.ENDLESS_MYSTERY_MEAT.get());
                output.accept(ModItems.CHILLED_SUNGLASSES.get());
                output.accept(createUpgradedSunglasses(com.leclowndu93150.loottickets.component.SunglassesUpgrades.EMPTY.withBlindnessImmunity()));
                output.accept(createUpgradedSunglasses(com.leclowndu93150.loottickets.component.SunglassesUpgrades.EMPTY.withClearUnderwater()));
                output.accept(createUpgradedSunglasses(com.leclowndu93150.loottickets.component.SunglassesUpgrades.EMPTY.withClearLava()));
                output.accept(createUpgradedSunglasses(com.leclowndu93150.loottickets.component.SunglassesUpgrades.EMPTY.withMobOutlines()));
                output.accept(createUpgradedSunglasses(com.leclowndu93150.loottickets.component.SunglassesUpgrades.EMPTY.withChestVision()));
                output.accept(createUpgradedSunglasses(com.leclowndu93150.loottickets.component.SunglassesUpgrades.EMPTY.withTrailVision()));
                output.accept(createUpgradedSunglasses(com.leclowndu93150.loottickets.component.SunglassesUpgrades.EMPTY.withStructureSight()));
                output.accept(com.leclowndu93150.loottickets.item.CreativeMaximizerItem.createMaxedSunglasses());
                if (net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(
                        com.leclowndu93150.loottickets.item.ChilledSunglassesItem.THAUMATURGE_GOGGLES_ITEM_ID)) {
                    output.accept(createUpgradedSunglasses(com.leclowndu93150.loottickets.component.SunglassesUpgrades.EMPTY.withGogglesOfRevealing()));
                }
                output.accept(ModItems.WEBSHAFT_WEAVER.get());
                output.accept(ModItems.SILKLINE_SLINGER.get());
                output.accept(ModItems.GLIMMERING_GELATIN.get());
                output.accept(ModItems.CURSED_SODA.get());
                output.accept(ModItems.GLIMMERING_COMPASS.get());
                output.accept(com.leclowndu93150.loottickets.item.UnchartedMapItem.createBuriedTreasureSample());
                output.accept(ModBlocks.BALLOONIUM_ITEM.get());
                output.accept(ModItems.SPLASH_MILK.get());
                output.accept(ModItems.MAGIC_DENTURES.get());
                output.accept(ModItems.CAT_SHAME_BILLBOARD.get());
                output.accept(ModItems.TRADERING_WAND.get());
                output.accept(ModBlocks.FRIENDERMAN_BOX_ITEM.get());
                output.accept(ModBlocks.FRIENDERMAN_CHEST_ITEM.get());
                output.accept(ModItems.BASE_IN_A_BOX.get());
                output.accept(ModItems.BASE_IN_A_BOX_V2.get());
                output.accept(com.leclowndu93150.loottickets.item.StructureBlockBagItem.createForStructure(
                    net.minecraft.resources.ResourceLocation.withDefaultNamespace("stronghold")
                ));
                output.accept(ModBlocks.REDEMPTION_CENTER_ITEM.get());
                output.accept(ModBlocks.PRIZE_COUNTER_ITEM.get());
                output.accept(ModBlocks.TRASH_HOPPER_ITEM.get());
                output.accept(ModBlocks.LOOT_CATALOG_ITEM.get());
                output.accept(ModBlocks.TICKET_PRINTER_ITEM.get());
                output.accept(ModBlocks.ENCHANTMENT_CRUCIBLE_ITEM.get());
                output.accept(ModBlocks.OVERWORLD_TROPHY_ITEM.get());
                output.accept(ModBlocks.NETHER_TROPHY_ITEM.get());
                output.accept(ModBlocks.END_TROPHY_ITEM.get());
                output.accept(ModBlocks.MODDED_DIMENSION_TROPHY_ITEM.get());
                parameters.holders().lookup(Registries.ENCHANTMENT).ifPresent(registry -> {
                    registry.get(ModEnchantments.TICKET_EXTRACTION).ifPresent(enchantment ->
                        output.accept(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(enchantment, 1)))
                    );
                    registry.get(ModEnchantments.MOB_TICKET_EXTRACTION).ifPresent(enchantment ->
                        output.accept(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(enchantment, 1)))
                    );
                });
            })
            .build()
        );

    private static net.minecraft.world.item.ItemStack createUpgradedSunglasses(
        com.leclowndu93150.loottickets.component.SunglassesUpgrades upgrades
    ) {
        net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(ModItems.CHILLED_SUNGLASSES.get());
        com.leclowndu93150.loottickets.item.ChilledSunglassesItem.setUpgrades(stack, upgrades);
        return stack;
    }
}
