package com.leclowndu93150.loottickets.recipe;

import com.leclowndu93150.loottickets.component.LootTicketData;
import com.leclowndu93150.loottickets.component.SunglassesUpgrades;
import com.leclowndu93150.loottickets.item.ChilledSunglassesItem;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import com.leclowndu93150.loottickets.registry.ModItems;
import com.leclowndu93150.loottickets.registry.ModRecipeSerializers;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

import java.util.Optional;

/**
 * Shapeless modular upgrade recipe for Chilled Sunglasses.
 * Supports applying any combination of upgrades in any order (individually or together):
 *  - 1x Nether Star + 1x Ancient City Loot Ticket -> Blindness & Darkness Immunity
 *  - 1x Thaumaturge Goggles of Revealing -> Goggles of Revealing (+5% Vis Discount)
 *  - 1x Slime Block + 1x Shipwreck Loot Ticket -> Clear Underwater Vision
 *  - 1x Magma Cream + 1x Bastion Remnant Loot Ticket -> Clear Lava Vision
 *  - 1x Amethyst Shard + 1x Warden Loot Ticket -> Sense Nearby Mob Outlines Through Walls
 */
public class SunglassesUpgradeRecipe extends CustomRecipe {

    public static final ResourceLocation WARDEN_LOOT_TABLE =
        ResourceLocation.withDefaultNamespace("entities/warden");

    public SunglassesUpgradeRecipe(CraftingBookCategory category) {
        super(category);
    }

    public static boolean isAncientCityTicket(ItemStack stack) {
        return matchesVanillaLootPrefix(stack, "chests/ancient_city");
    }

    public static boolean isShipwreckTicket(ItemStack stack) {
        return matchesVanillaLootPrefix(stack, "chests/shipwreck_");
    }

    public static boolean isBastionTicket(ItemStack stack) {
        return matchesVanillaLootPrefix(stack, "chests/bastion_");
    }

    public static boolean isWardenTicket(ItemStack stack) {
        if (!stack.is(ModItems.LOOT_TICKET.get())) {
            return false;
        }
        LootTicketData data = stack.get(ModDataComponents.LOOT_TICKET_DATA.get());
        return data != null && WARDEN_LOOT_TABLE.equals(data.lootTable().location());
    }

    private static boolean matchesVanillaLootPrefix(ItemStack stack, String pathPrefix) {
        if (!stack.is(ModItems.LOOT_TICKET.get())) {
            return false;
        }
        LootTicketData data = stack.get(ModDataComponents.LOOT_TICKET_DATA.get());
        if (data == null) {
            return false;
        }
        ResourceLocation table = data.lootTable().location();
        return "minecraft".equals(table.getNamespace()) && table.getPath().startsWith(pathPrefix);
    }

    public static boolean isThaumaturgeGoggles(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Optional<Item> goggles = BuiltInRegistries.ITEM.getOptional(ChilledSunglassesItem.THAUMATURGE_GOGGLES_ITEM_ID);
        return goggles.isPresent() && stack.is(goggles.get());
    }

    private record ParsedCraft(
        ItemStack sunglasses,
        boolean addBlindness,
        boolean addGoggles,
        boolean addUnderwater,
        boolean addLava,
        boolean addMobOutlines
    ) {}

    private static ParsedCraft parse(CraftingInput input) {
        ItemStack sunglasses = ItemStack.EMPTY;
        int netherStars = 0;
        int ancientCityTickets = 0;
        int slimeBlocks = 0;
        int shipwreckTickets = 0;
        int magmaCreams = 0;
        int bastionTickets = 0;
        int amethystShards = 0;
        int wardenTickets = 0;
        int goggles = 0;

        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.is(ModItems.CHILLED_SUNGLASSES.get())) {
                if (!sunglasses.isEmpty()) {
                    return null;
                }
                sunglasses = stack;
            } else if (stack.is(Items.NETHER_STAR)) {
                if (++netherStars > 1) {
                    return null;
                }
            } else if (isAncientCityTicket(stack)) {
                if (++ancientCityTickets > 1) {
                    return null;
                }
            } else if (stack.is(Items.SLIME_BLOCK)) {
                if (++slimeBlocks > 1) {
                    return null;
                }
            } else if (isShipwreckTicket(stack)) {
                if (++shipwreckTickets > 1) {
                    return null;
                }
            } else if (stack.is(Items.MAGMA_CREAM)) {
                if (++magmaCreams > 1) {
                    return null;
                }
            } else if (isBastionTicket(stack)) {
                if (++bastionTickets > 1) {
                    return null;
                }
            } else if (stack.is(Items.AMETHYST_SHARD)) {
                if (++amethystShards > 1) {
                    return null;
                }
            } else if (isWardenTicket(stack)) {
                if (++wardenTickets > 1) {
                    return null;
                }
            } else if (isThaumaturgeGoggles(stack)) {
                if (++goggles > 1) {
                    return null;
                }
            } else {
                return null;
            }
        }

        if (sunglasses.isEmpty()) {
            return null;
        }
        if (netherStars != ancientCityTickets) {
            return null;
        }
        if (slimeBlocks != shipwreckTickets) {
            return null;
        }
        if (magmaCreams != bastionTickets) {
            return null;
        }
        if (amethystShards != wardenTickets) {
            return null;
        }

        boolean addBlindness = netherStars == 1;
        boolean addGoggles = goggles == 1;
        boolean addUnderwater = slimeBlocks == 1;
        boolean addLava = magmaCreams == 1;
        boolean addMobOutlines = amethystShards == 1;

        if (!addBlindness && !addGoggles && !addUnderwater && !addLava && !addMobOutlines) {
            return null;
        }

        // Prevent accidentally wasting ingredients for an upgrade already installed
        SunglassesUpgrades current = ChilledSunglassesItem.getUpgrades(sunglasses);
        if ((addBlindness && current.blindnessImmunity())
            || (addGoggles && current.gogglesOfRevealing())
            || (addUnderwater && current.clearUnderwater())
            || (addLava && current.clearLava())
            || (addMobOutlines && current.mobOutlines())) {
            return null;
        }

        return new ParsedCraft(sunglasses, addBlindness, addGoggles, addUnderwater, addLava, addMobOutlines);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return parse(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ParsedCraft parsed = parse(input);
        if (parsed == null) {
            return ItemStack.EMPTY;
        }
        ItemStack result = parsed.sunglasses().copyWithCount(1);
        SunglassesUpgrades upgrades = ChilledSunglassesItem.getUpgrades(result);
        if (parsed.addBlindness()) {
            upgrades = upgrades.withBlindnessImmunity();
        }
        if (parsed.addGoggles()) {
            upgrades = upgrades.withGogglesOfRevealing();
        }
        if (parsed.addUnderwater()) {
            upgrades = upgrades.withClearUnderwater();
        }
        if (parsed.addLava()) {
            upgrades = upgrades.withClearLava();
        }
        if (parsed.addMobOutlines()) {
            upgrades = upgrades.withMobOutlines();
        }
        ChilledSunglassesItem.setUpgrades(result, upgrades);
        return result;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeSerializers.SUNGLASSES_UPGRADE.get();
    }
}
