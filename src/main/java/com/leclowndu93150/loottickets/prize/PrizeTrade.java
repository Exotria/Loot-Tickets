package com.leclowndu93150.loottickets.prize;

import com.leclowndu93150.loottickets.component.LootTicketData;
import com.leclowndu93150.loottickets.component.SpawnerTicketData;
import com.leclowndu93150.loottickets.component.SunglassesUpgrades;
import com.leclowndu93150.loottickets.item.ChilledSunglassesItem;
import com.leclowndu93150.loottickets.item.LootTicketItem;
import com.leclowndu93150.loottickets.item.SpawnerTicketItem;
import com.leclowndu93150.loottickets.item.TicketBagItem;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import com.leclowndu93150.loottickets.registry.ModItems;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record PrizeTrade(PrizeOutput output, List<TicketCost> costs) {

    public static final StreamCodec<RegistryFriendlyByteBuf, PrizeTrade> STREAM_CODEC = StreamCodec.composite(
        PrizeOutput.STREAM_CODEC,
        PrizeTrade::output,
        TicketCost.LIST_STREAM_CODEC,
        PrizeTrade::costs,
        PrizeTrade::new
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, List<PrizeTrade>> LIST_STREAM_CODEC =
        STREAM_CODEC.apply(ByteBufCodecs.list());

    @Nullable
    public static PrizeTrade parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }

        String[] parts = raw.split("\\|");
        if (parts.length != 2) {
            return null;
        }

        PrizeOutput output = PrizeOutput.parse(parts[0].trim());
        if (output == null) {
            return null;
        }

        String[] costParts = parts[1].split(",");
        List<TicketCost> costs = new ArrayList<>();
        for (String costPart : costParts) {
            String trimmed = costPart.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            TicketCost cost = TicketCost.parse(trimmed);
            if (cost == null) {
                return null;
            }
            costs.add(cost);
        }

        if (costs.isEmpty()) {
            return null;
        }

        return new PrizeTrade(output, List.copyOf(costs));
    }

    public static PrizeTrade createDynamicSpawnerTrade(ResourceLocation entityId, int cost) {
        return new PrizeTrade(
            new PrizeOutput(OutputType.SPAWNER, entityId, 1),
            List.of(new TicketCost(TicketKind.SPAWNER, MatchType.EXACT, entityId.getNamespace(), entityId.getPath(), cost))
        );
    }

    public static PrizeTrade createSpawnerPreviewTrade(int cost) {
        return new PrizeTrade(
            new PrizeOutput(OutputType.SPAWNER_PREVIEW, ResourceLocation.withDefaultNamespace("spawner"), 1),
            List.of(new TicketCost(TicketKind.SPAWNER, MatchType.ANY, "", "", cost))
        );
    }

    public static PrizeTrade createDynamicMobToSpawnerTicketTrade(ResourceLocation mobLootTableId, ResourceLocation entityId, int cost) {
        return new PrizeTrade(
            new PrizeOutput(OutputType.SPAWNER_TICKET, entityId, 1),
            List.of(new TicketCost(TicketKind.LOOT, MatchType.EXACT, mobLootTableId.getNamespace(), mobLootTableId.getPath(), cost))
        );
    }

    public static PrizeTrade createMobToSpawnerPreviewTrade(int cost) {
        return new PrizeTrade(
            new PrizeOutput(OutputType.MOB_SPAWNER_TICKET_PREVIEW, ResourceLocation.withDefaultNamespace("witch"), 1),
            List.of(new TicketCost(TicketKind.LOOT, MatchType.PREFIX, "minecraft", "entities/", cost))
        );
    }

    public static PrizeTrade createDynamicStructureBlockTrade(ResourceLocation chestLootTableId, ResourceLocation structureId) {
        return new PrizeTrade(
            new PrizeOutput(OutputType.STRUCTURE_BLOCK_BAG, structureId, 1),
            List.of(new TicketCost(TicketKind.LOOT, MatchType.EXACT, chestLootTableId.getNamespace(), chestLootTableId.getPath(), 1))
        );
    }

    public static PrizeTrade createStructureBlockPreviewTrade() {
        return new PrizeTrade(
            new PrizeOutput(OutputType.STRUCTURE_BLOCK_BAG_PREVIEW, ResourceLocation.withDefaultNamespace("stronghold"), 1),
            List.of(new TicketCost(TicketKind.LOOT, MatchType.PREFIX, "minecraft", "chests/", 1))
        );
    }

    public boolean isPreviewOnly() {
        return output.type() == OutputType.SPAWNER_PREVIEW
            || output.type() == OutputType.MOB_SPAWNER_TICKET_PREVIEW
            || output.type() == OutputType.STRUCTURE_BLOCK_BAG_PREVIEW;
    }

    public boolean hasAllRequiredItemsPresent() {
        for (TicketCost cost : costs) {
            if (cost.ticketKind() == TicketKind.ITEM) {
                ResourceLocation itemId = ResourceLocation.fromNamespaceAndPath(cost.namespace(), cost.pathPattern());
                if (!BuiltInRegistries.ITEM.containsKey(itemId)) {
                    return false;
                }
            }
        }
        return true;
    }

    public ItemStack createOutputStack(HolderLookup.Provider registries) {
        return createOutputStack(registries, List.of());
    }

    public ItemStack createOutputStack(HolderLookup.Provider registries, List<ItemStack> inputStacks) {
        if (output.type() == OutputType.SUNGLASSES_UPGRADE) {
            ResourceLocation upgradeId = output.targetId();
            if (!SunglassesUpgrades.isKnownUpgrade(upgradeId)) {
                return ItemStack.EMPTY;
            }
            for (ItemStack stack : inputStacks) {
                if (!stack.isEmpty() && stack.is(ModItems.CHILLED_SUNGLASSES.get())
                        && !ChilledSunglassesItem.getUpgrades(stack).hasUpgrade(upgradeId)) {
                    ItemStack upgraded = stack.copyWithCount(1);
                    ChilledSunglassesItem.setUpgrades(
                        upgraded,
                        ChilledSunglassesItem.getUpgrades(upgraded).withUpgrade(upgradeId)
                    );
                    return upgraded;
                }
            }
            ItemStack preview = new ItemStack(ModItems.CHILLED_SUNGLASSES.get());
            ChilledSunglassesItem.setUpgrades(preview, SunglassesUpgrades.EMPTY.withUpgrade(upgradeId));
            return preview;
        }
        if (output.type() == OutputType.WAND_UPGRADE) {
            ResourceLocation upgradeId = output.targetId();
            if (!com.leclowndu93150.loottickets.component.WandUpgrades.isKnownUpgrade(upgradeId)) {
                return ItemStack.EMPTY;
            }
            // Carry over GlowMarkerData if absorbing a Glow Marker item!
            com.leclowndu93150.loottickets.component.GlowMarkerData absorbedMarkerData = null;
            for (ItemStack stack : inputStacks) {
                if (!stack.isEmpty() && stack.is(ModItems.GLOW_MARKER.get())) {
                    absorbedMarkerData = stack.get(ModDataComponents.GLOW_MARKER_DATA.get());
                    break;
                }
            }
            for (ItemStack stack : inputStacks) {
                if (!stack.isEmpty() && stack.is(ModItems.TICKET_EXTRACTOR.get())
                        && com.leclowndu93150.loottickets.item.TicketExtractorItem.getUpgrades(stack).canApplyUpgrade(upgradeId)) {
                    ItemStack upgraded = stack.copyWithCount(1);
                    com.leclowndu93150.loottickets.item.TicketExtractorItem.setUpgrades(
                        upgraded,
                        com.leclowndu93150.loottickets.item.TicketExtractorItem.getUpgrades(upgraded).withUpgrade(upgradeId)
                    );
                    if (absorbedMarkerData != null && !upgraded.has(ModDataComponents.GLOW_MARKER_DATA.get())) {
                        upgraded.set(ModDataComponents.GLOW_MARKER_DATA.get(), absorbedMarkerData);
                    }
                    return upgraded;
                }
            }
            ItemStack preview = new ItemStack(ModItems.TICKET_EXTRACTOR.get());
            com.leclowndu93150.loottickets.item.TicketExtractorItem.setUpgrades(
                preview,
                com.leclowndu93150.loottickets.component.WandUpgrades.EMPTY.withUpgrade(upgradeId)
            );
            return preview;
        }
        return output.createStack(registries);
    }

    public boolean hasWildcardCost() {
        for (TicketCost cost : costs) {
            if (cost.isWildcard()) {
                return true;
            }
        }
        return false;
    }

    public boolean canAfford(ItemStack inputStack) {
        return canAfford(List.of(inputStack));
    }

    public boolean canAfford(List<ItemStack> inputStacks) {
        return canAffordInternal(inputStacks, false);
    }

    private boolean canAffordIncludingBagWildcards(List<ItemStack> inputStacks) {
        return canAffordInternal(inputStacks, true);
    }

    public boolean needsManualTicketsFromBag(List<ItemStack> inputStacks) {
        if (isPreviewOnly() || inputStacks.isEmpty() || costs.isEmpty() || !hasWildcardCost()) {
            return false;
        }
        boolean hasBag = false;
        for (ItemStack stack : inputStacks) {
            if (!stack.isEmpty() && stack.is(ModItems.TICKET_BAG.get())) {
                hasBag = true;
                break;
            }
        }
        return hasBag && !canAfford(inputStacks) && canAffordIncludingBagWildcards(inputStacks);
    }

    private boolean hasEligibleSunglassesForUpgrade(List<ItemStack> inputStacks, ResourceLocation upgradeId) {
        if (!SunglassesUpgrades.isKnownUpgrade(upgradeId)) {
            return false;
        }
        for (ItemStack stack : inputStacks) {
            if (!stack.isEmpty() && stack.is(ModItems.CHILLED_SUNGLASSES.get())
                    && !ChilledSunglassesItem.getUpgrades(stack).hasUpgrade(upgradeId)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasEligibleWandForUpgrade(List<ItemStack> inputStacks, ResourceLocation upgradeId) {
        if (!com.leclowndu93150.loottickets.component.WandUpgrades.isKnownUpgrade(upgradeId)) {
            return false;
        }
        for (ItemStack stack : inputStacks) {
            if (!stack.isEmpty() && stack.is(ModItems.TICKET_EXTRACTOR.get())
                    && com.leclowndu93150.loottickets.item.TicketExtractorItem.getUpgrades(stack).canApplyUpgrade(upgradeId)) {
                return true;
            }
        }
        return false;
    }

    private boolean canAffordInternal(List<ItemStack> inputStacks, boolean allowBagWildcards) {
        if (isPreviewOnly() || inputStacks.isEmpty() || costs.isEmpty() || !hasAllRequiredItemsPresent()) {
            return false;
        }

        if (output.type() == OutputType.SUNGLASSES_UPGRADE
                && !hasEligibleSunglassesForUpgrade(inputStacks, output.targetId())) {
            return false;
        }
        if (output.type() == OutputType.WAND_UPGRADE
                && !hasEligibleWandForUpgrade(inputStacks, output.targetId())) {
            return false;
        }

        Map<ResourceLocation, Integer> directLoot = extractDirectTicketCounts(inputStacks, TicketKind.LOOT);
        Map<ResourceLocation, Integer> bagLoot = extractUnlockedBagTicketCounts(inputStacks, TicketKind.LOOT);
        Map<ResourceLocation, Integer> directSpawner = extractDirectTicketCounts(inputStacks, TicketKind.SPAWNER);
        Map<ResourceLocation, Integer> bagSpawner = extractUnlockedBagTicketCounts(inputStacks, TicketKind.SPAWNER);
        Map<ResourceLocation, Integer> directItem = extractDirectItemCountsForTrade(inputStacks);

        if (directLoot.isEmpty() && bagLoot.isEmpty()
                && directSpawner.isEmpty() && bagSpawner.isEmpty()
                && directItem.isEmpty()) {
            return false;
        }

        List<TicketCost> sortedCosts = getCostsBySpecificity();
        for (TicketCost cost : sortedCosts) {
            Map<ResourceLocation, Integer> directPool = switch (cost.ticketKind()) {
                case LOOT -> directLoot;
                case SPAWNER -> directSpawner;
                case ITEM -> directItem;
            };
            int remaining = takeFromPool(directPool, cost, cost.count());

            if (remaining > 0 && (cost.allowsTicketBag() || (allowBagWildcards && cost.ticketKind() != TicketKind.ITEM))) {
                Map<ResourceLocation, Integer> bagPool = switch (cost.ticketKind()) {
                    case LOOT -> bagLoot;
                    case SPAWNER -> bagSpawner;
                    case ITEM -> null;
                };
                if (bagPool != null) {
                    remaining = takeFromPool(bagPool, cost, remaining);
                }
            }

            if (remaining > 0) {
                return false;
            }
        }

        return true;
    }

    private Map<ResourceLocation, Integer> extractDirectItemCountsForTrade(List<ItemStack> inputStacks) {
        if (output.type() != OutputType.SUNGLASSES_UPGRADE && output.type() != OutputType.WAND_UPGRADE) {
            return extractDirectTicketCounts(inputStacks, TicketKind.ITEM);
        }
        ResourceLocation upgradeId = output.targetId();
        Map<ResourceLocation, Integer> counts = new LinkedHashMap<>();
        for (ItemStack inputStack : inputStacks) {
            if (inputStack.isEmpty()) {
                continue;
            }
            if (output.type() == OutputType.SUNGLASSES_UPGRADE
                    && inputStack.is(ModItems.CHILLED_SUNGLASSES.get())
                    && ChilledSunglassesItem.getUpgrades(inputStack).hasUpgrade(upgradeId)) {
                continue;
            }
            if (output.type() == OutputType.WAND_UPGRADE
                    && inputStack.is(ModItems.TICKET_EXTRACTOR.get())
                    && !com.leclowndu93150.loottickets.item.TicketExtractorItem.getUpgrades(inputStack).canApplyUpgrade(upgradeId)) {
                continue;
            }
            ResourceLocation directId = getIdForKind(inputStack, TicketKind.ITEM);
            if (directId != null) {
                counts.merge(directId, inputStack.getCount(), Integer::sum);
            }
        }
        return counts;
    }

    private static int takeFromPool(Map<ResourceLocation, Integer> pool, TicketCost cost, int remaining) {
        for (Map.Entry<ResourceLocation, Integer> entry : pool.entrySet()) {
            if (remaining <= 0) {
                break;
            }
            int have = entry.getValue();
            if (have > 0 && cost.matches(entry.getKey())) {
                int take = Math.min(remaining, have);
                entry.setValue(have - take);
                remaining -= take;
            }
        }
        return remaining;
    }

    public boolean consumeTickets(ItemStack inputStack) {
        return consumeTickets(List.of(inputStack));
    }

    public boolean consumeTickets(List<ItemStack> inputStacks) {
        if (!canAfford(inputStacks)) {
            return false;
        }

        // Pre-copy any Ticket Bag contents so multi-cost consumption across bags is clean and atomic
        List<List<ItemStack>> bagCopies = new ArrayList<>(inputStacks.size());
        for (ItemStack stack : inputStacks) {
            if (!stack.isEmpty() && stack.is(ModItems.TICKET_BAG.get())) {
                ItemContainerContents contents = stack.get(ModDataComponents.BAG_CONTENTS.get());
                List<ItemStack> bagItems = new ArrayList<>(TicketBagItem.CONTAINER_SIZE);
                for (int i = 0; i < TicketBagItem.CONTAINER_SIZE; i++) {
                    if (contents != null && i < contents.getSlots()) {
                        bagItems.add(contents.getStackInSlot(i).copy());
                    } else {
                        bagItems.add(ItemStack.EMPTY);
                    }
                }
                bagCopies.add(bagItems);
            } else {
                bagCopies.add(null);
            }
        }

        List<TicketCost> sortedCosts = getCostsBySpecificity();
        for (TicketCost cost : sortedCosts) {
            int remaining = cost.count();

            // Pass 1: Consume direct loose tickets/items in input slots first
            for (int i = 0; i < inputStacks.size() && remaining > 0; i++) {
                ItemStack slotStack = inputStacks.get(i);
                if (slotStack.isEmpty()) {
                    continue;
                }
                if (output.type() == OutputType.SUNGLASSES_UPGRADE
                        && cost.ticketKind() == TicketKind.ITEM
                        && slotStack.is(ModItems.CHILLED_SUNGLASSES.get())
                        && ChilledSunglassesItem.getUpgrades(slotStack).hasUpgrade(output.targetId())) {
                    continue;
                }
                if (output.type() == OutputType.WAND_UPGRADE
                        && cost.ticketKind() == TicketKind.ITEM
                        && slotStack.is(ModItems.TICKET_EXTRACTOR.get())
                        && !com.leclowndu93150.loottickets.item.TicketExtractorItem.getUpgrades(slotStack).canApplyUpgrade(output.targetId())) {
                    continue;
                }
                ResourceLocation directId = getIdForKind(slotStack, cost.ticketKind());
                if (directId != null && cost.matches(directId)) {
                    int take = Math.min(remaining, slotStack.getCount());
                    slotStack.shrink(take);
                    remaining -= take;
                }
            }

            // Pass 2: For exact-match ticket costs only, consume unlocked slots inside Ticket Bags
            if (remaining > 0 && cost.allowsTicketBag()) {
                for (int i = 0; i < inputStacks.size() && remaining > 0; i++) {
                    ItemStack bagStack = inputStacks.get(i);
                    List<ItemStack> bagItems = bagCopies.get(i);
                    if (bagItems == null || bagStack.isEmpty()) {
                        continue;
                    }
                    for (int bagIdx = 0; bagIdx < bagItems.size() && remaining > 0; bagIdx++) {
                        if (TicketBagItem.isSlotLocked(bagStack, bagIdx)) {
                            continue;
                        }
                        ItemStack bagSlot = bagItems.get(bagIdx);
                        ResourceLocation bagTicketId = getIdForKind(bagSlot, cost.ticketKind());
                        if (bagTicketId != null && cost.matches(bagTicketId)) {
                            int take = Math.min(remaining, bagSlot.getCount());
                            bagSlot.shrink(take);
                            remaining -= take;
                        }
                    }
                }
            }

            if (remaining > 0) {
                return false;
            }
        }

        // Persist updated Ticket Bag contents back onto the stacks
        for (int i = 0; i < inputStacks.size(); i++) {
            List<ItemStack> bagItems = bagCopies.get(i);
            if (bagItems != null) {
                inputStacks.get(i).set(ModDataComponents.BAG_CONTENTS.get(), ItemContainerContents.fromItems(bagItems));
            }
        }

        return true;
    }

    @Nullable
    private static ResourceLocation getIdForKind(ItemStack stack, TicketKind kind) {
        if (stack.isEmpty()) {
            return null;
        }
        return switch (kind) {
            case LOOT -> {
                if (LootTicketItem.isAnyLootTicket(stack)) {
                    LootTicketData data = stack.get(ModDataComponents.LOOT_TICKET_DATA.get());
                    yield data != null ? data.lootTable().location() : null;
                }
                yield null;
            }
            case SPAWNER -> {
                if (stack.is(ModItems.SPAWNER_TICKET.get())) {
                    SpawnerTicketData data = stack.get(ModDataComponents.SPAWNER_TICKET_DATA.get());
                    yield data != null ? data.entityType() : null;
                }
                yield null;
            }
            case ITEM -> BuiltInRegistries.ITEM.getKey(stack.getItem());
        };
    }

    public static Map<ResourceLocation, Integer> extractDirectTicketCounts(List<ItemStack> inputStacks, TicketKind kind) {
        Map<ResourceLocation, Integer> counts = new LinkedHashMap<>();
        for (ItemStack inputStack : inputStacks) {
            if (inputStack.isEmpty()) {
                continue;
            }
            ResourceLocation directId = getIdForKind(inputStack, kind);
            if (directId != null) {
                counts.merge(directId, inputStack.getCount(), Integer::sum);
            }
        }
        return counts;
    }

    public static Map<ResourceLocation, Integer> extractUnlockedBagTicketCounts(List<ItemStack> inputStacks, TicketKind kind) {
        Map<ResourceLocation, Integer> counts = new LinkedHashMap<>();
        if (kind == TicketKind.ITEM) {
            return counts;
        }
        for (ItemStack inputStack : inputStacks) {
            if (inputStack.isEmpty() || !inputStack.is(ModItems.TICKET_BAG.get())) {
                continue;
            }
            ItemContainerContents contents = inputStack.get(ModDataComponents.BAG_CONTENTS.get());
            if (contents != null) {
                for (int i = 0; i < contents.getSlots(); i++) {
                    if (TicketBagItem.isSlotLocked(inputStack, i)) {
                        continue;
                    }
                    ItemStack slotStack = contents.getStackInSlot(i);
                    ResourceLocation id = getIdForKind(slotStack, kind);
                    if (id != null) {
                        counts.merge(id, slotStack.getCount(), Integer::sum);
                    }
                }
            }
        }
        return counts;
    }

    public static Map<ResourceLocation, Integer> extractTicketCounts(ItemStack inputStack, TicketKind kind) {
        return extractTicketCounts(List.of(inputStack), kind);
    }

    public static Map<ResourceLocation, Integer> extractTicketCounts(List<ItemStack> inputStacks, TicketKind kind) {
        Map<ResourceLocation, Integer> counts = extractDirectTicketCounts(inputStacks, kind);
        for (Map.Entry<ResourceLocation, Integer> entry : extractUnlockedBagTicketCounts(inputStacks, kind).entrySet()) {
            counts.merge(entry.getKey(), entry.getValue(), Integer::sum);
        }
        return counts;
    }

    public static int countMatchingTickets(TicketCost cost, ItemStack inputStack) {
        return countMatchingTickets(cost, List.of(inputStack));
    }

    public static int countMatchingTickets(TicketCost cost, List<ItemStack> inputStacks) {
        int total = 0;
        for (Map.Entry<ResourceLocation, Integer> entry : extractTicketCounts(inputStacks, cost.ticketKind()).entrySet()) {
            if (cost.matches(entry.getKey())) {
                total += entry.getValue();
            }
        }
        return total;
    }

    public static int countMatchingDirectTickets(TicketCost cost, List<ItemStack> inputStacks) {
        int total = 0;
        for (Map.Entry<ResourceLocation, Integer> entry : extractDirectTicketCounts(inputStacks, cost.ticketKind()).entrySet()) {
            if (cost.matches(entry.getKey())) {
                total += entry.getValue();
            }
        }
        return total;
    }

    public static int countMatchingUnlockedBagTickets(TicketCost cost, List<ItemStack> inputStacks) {
        int total = 0;
        for (Map.Entry<ResourceLocation, Integer> entry : extractUnlockedBagTicketCounts(inputStacks, cost.ticketKind()).entrySet()) {
            if (cost.matches(entry.getKey())) {
                total += entry.getValue();
            }
        }
        return total;
    }

    private List<TicketCost> getCostsBySpecificity() {
        List<TicketCost> sorted = new ArrayList<>(costs);
        sorted.sort(Comparator.comparingInt((TicketCost c) -> c.matchType().specificity()).reversed());
        return sorted;
    }

    public enum TicketKind {
        LOOT,
        SPAWNER,
        ITEM;

        public static final StreamCodec<ByteBuf, TicketKind> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(i -> values()[Math.clamp(i, 0, values().length - 1)], Enum::ordinal);
    }

    public enum OutputType {
        ITEM,
        TICKET,
        ENCHANTED_BOOK,
        SPAWNER_TICKET,
        SPAWNER,
        SPAWNER_PREVIEW,
        SUNGLASSES_UPGRADE,
        WAND_UPGRADE,
        MOB_SPAWNER_TICKET_PREVIEW,
        STRUCTURE_BLOCK_BAG,
        STRUCTURE_BLOCK_BAG_PREVIEW;

        public static final StreamCodec<ByteBuf, OutputType> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(i -> values()[Math.clamp(i, 0, values().length - 1)], Enum::ordinal);
    }

    public record PrizeOutput(OutputType type, ResourceLocation targetId, int amount) {

        public static final StreamCodec<RegistryFriendlyByteBuf, PrizeOutput> STREAM_CODEC = StreamCodec.composite(
            OutputType.STREAM_CODEC,
            PrizeOutput::type,
            ResourceLocation.STREAM_CODEC,
            PrizeOutput::targetId,
            ByteBufCodecs.VAR_INT,
            PrizeOutput::amount,
            PrizeOutput::new
        );

        @Nullable
        public static PrizeOutput parse(String raw) {
            if (raw == null || raw.isBlank()) {
                return null;
            }

            OutputType type = OutputType.ITEM;
            String body = raw.trim();

            if (body.startsWith("spawner_ticket:")) {
                type = OutputType.SPAWNER_TICKET;
                body = body.substring("spawner_ticket:".length());
            } else if (body.startsWith("spawner:")) {
                type = OutputType.SPAWNER;
                body = body.substring("spawner:".length());
            } else if (body.startsWith("ticket:")) {
                type = OutputType.TICKET;
                body = body.substring("ticket:".length());
            } else if (body.startsWith("enchanted_book:")) {
                type = OutputType.ENCHANTED_BOOK;
                body = body.substring("enchanted_book:".length());
            } else if (body.startsWith("sunglasses_upgrade:")) {
                type = OutputType.SUNGLASSES_UPGRADE;
                body = body.substring("sunglasses_upgrade:".length());
            } else if (body.startsWith("wand_upgrade:")) {
                type = OutputType.WAND_UPGRADE;
                body = body.substring("wand_upgrade:".length());
            }

            int amount = 1;
            if (type != OutputType.SUNGLASSES_UPGRADE && type != OutputType.WAND_UPGRADE) {
                int lastColon = body.lastIndexOf(':');
                if (lastColon > 0) {
                    String potentialAmount = body.substring(lastColon + 1);
                    String beforeLast = body.substring(0, lastColon);
                    // Only treat trailing segment as amount if there is still a namespace:path before it
                    if (beforeLast.contains(":") && isPositiveInt(potentialAmount)) {
                        amount = Integer.parseInt(potentialAmount);
                        body = beforeLast;
                    }
                }
            }

            int maxAmount = type == OutputType.ENCHANTED_BOOK ? 255 : 64;
            if (amount < 1 || amount > maxAmount) {
                return null;
            }

            ResourceLocation id = ResourceLocation.tryParse(body);
            if (id == null) {
                return null;
            }
            if (type == OutputType.SUNGLASSES_UPGRADE && !SunglassesUpgrades.isKnownUpgrade(id)) {
                return null;
            }
            if (type == OutputType.WAND_UPGRADE
                    && !com.leclowndu93150.loottickets.component.WandUpgrades.isKnownUpgrade(id)) {
                return null;
            }

            return new PrizeOutput(type, id, amount);
        }

        public ItemStack createStack(HolderLookup.Provider registries) {
            return switch (type) {
                case ITEM -> {
                    Item item = BuiltInRegistries.ITEM.getOptional(targetId).orElse(Items.AIR);
                    if (item == Items.AIR) {
                        yield ItemStack.EMPTY;
                    }
                    yield new ItemStack(item, Math.min(amount, item.getDefaultMaxStackSize()));
                }
                case TICKET -> {
                    ResourceKey<LootTable> lootKey = ResourceKey.create(Registries.LOOT_TABLE, targetId);
                    ItemStack ticket = LootTicketItem.createTicketForTable(lootKey);
                    ticket.setCount(Math.min(amount, ticket.getMaxStackSize()));
                    yield ticket;
                }
                case SPAWNER_TICKET -> SpawnerTicketItem.createTicket(
                    ModItems.SPAWNER_TICKET.get(),
                    targetId,
                    Math.min(amount, ModItems.SPAWNER_TICKET.get().getDefaultMaxStackSize())
                );
                case MOB_SPAWNER_TICKET_PREVIEW -> SpawnerTicketItem.createTicket(
                    ModItems.SPAWNER_TICKET.get(),
                    targetId,
                    1
                );
                case SPAWNER -> {
                    if (!BuiltInRegistries.ENTITY_TYPE.containsKey(targetId)) {
                        yield ItemStack.EMPTY;
                    }
                    yield SpawnerTicketItem.createSpawnerStack(targetId, amount);
                }
                case SPAWNER_PREVIEW -> new ItemStack(Items.SPAWNER, 1);
                case STRUCTURE_BLOCK_BAG -> com.leclowndu93150.loottickets.item.StructureBlockBagItem.createForStructure(targetId);
                case STRUCTURE_BLOCK_BAG_PREVIEW -> new ItemStack(ModItems.STRUCTURE_BLOCK_BAG.get(), 1);
                case ENCHANTED_BOOK -> registries.lookup(Registries.ENCHANTMENT)
                    .flatMap(reg -> reg.get(ResourceKey.create(Registries.ENCHANTMENT, targetId)))
                    .map(holder -> EnchantedBookItem.createForEnchantment(new EnchantmentInstance(holder, amount)))
                    .orElse(ItemStack.EMPTY);
                case SUNGLASSES_UPGRADE -> {
                    if (!SunglassesUpgrades.isKnownUpgrade(targetId)) {
                        yield ItemStack.EMPTY;
                    }
                    ItemStack preview = new ItemStack(ModItems.CHILLED_SUNGLASSES.get());
                    ChilledSunglassesItem.setUpgrades(preview, SunglassesUpgrades.EMPTY.withUpgrade(targetId));
                    yield preview;
                }
                case WAND_UPGRADE -> {
                    if (!com.leclowndu93150.loottickets.component.WandUpgrades.isKnownUpgrade(targetId)) {
                        yield ItemStack.EMPTY;
                    }
                    ItemStack preview = new ItemStack(ModItems.TICKET_EXTRACTOR.get());
                    com.leclowndu93150.loottickets.item.TicketExtractorItem.setUpgrades(
                        preview,
                        com.leclowndu93150.loottickets.component.WandUpgrades.EMPTY.withUpgrade(targetId)
                    );
                    yield preview;
                }
            };
        }
    }

    public enum MatchType {
        ANY(0),
        NAMESPACE(1),
        PREFIX(2),
        EXACT(3);

        private final int specificity;

        MatchType(int specificity) {
            this.specificity = specificity;
        }

        public int specificity() {
            return specificity;
        }

        public static final StreamCodec<ByteBuf, MatchType> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(i -> values()[Math.clamp(i, 0, values().length - 1)], Enum::ordinal);
    }

    public record TicketCost(TicketKind ticketKind, MatchType matchType, String namespace, String pathPattern, int count) {

        public static final StreamCodec<RegistryFriendlyByteBuf, TicketCost> STREAM_CODEC = StreamCodec.composite(
            TicketKind.STREAM_CODEC,
            TicketCost::ticketKind,
            MatchType.STREAM_CODEC,
            TicketCost::matchType,
            ByteBufCodecs.STRING_UTF8,
            TicketCost::namespace,
            ByteBufCodecs.STRING_UTF8,
            TicketCost::pathPattern,
            ByteBufCodecs.VAR_INT,
            TicketCost::count,
            TicketCost::new
        );

        public static final StreamCodec<RegistryFriendlyByteBuf, List<TicketCost>> LIST_STREAM_CODEC =
            STREAM_CODEC.apply(ByteBufCodecs.list());

        @Nullable
        public static TicketCost parse(String raw) {
            if (raw == null || raw.isBlank()) {
                return null;
            }

            String body = raw.trim();
            TicketKind kind = TicketKind.LOOT;
            if (body.startsWith("spawner:")) {
                kind = TicketKind.SPAWNER;
                body = body.substring("spawner:".length());
            } else if (body.startsWith("item:")) {
                kind = TicketKind.ITEM;
                body = body.substring("item:".length());
            }

            int count = 1;
            int lastColon = body.lastIndexOf(':');
            if (lastColon > 0) {
                String tail = body.substring(lastColon + 1);
                if (isPositiveInt(tail)) {
                    count = Integer.parseInt(tail);
                    body = body.substring(0, lastColon);
                }
            }

            if (count < 1 || count > 9999) {
                return null;
            }

            if (kind == TicketKind.ITEM) {
                ResourceLocation itemId = ResourceLocation.tryParse(body);
                if (itemId == null) {
                    return null;
                }
                return new TicketCost(TicketKind.ITEM, MatchType.EXACT, itemId.getNamespace(), itemId.getPath(), count);
            }

            if (body.equals("*") || body.equalsIgnoreCase("any")) {
                return new TicketCost(kind, MatchType.ANY, "", "", count);
            }

            int colon = body.indexOf(':');
            if (colon <= 0 || colon == body.length() - 1) {
                return null;
            }

            String ns = body.substring(0, colon);
            String path = body.substring(colon + 1);

            if (!ResourceLocation.isValidNamespace(ns)) {
                return null;
            }

            if (path.equals("*")) {
                return new TicketCost(kind, MatchType.NAMESPACE, ns, "", count);
            }

            if (path.endsWith("*")) {
                String prefix = path.substring(0, path.length() - 1);
                if (prefix.isEmpty() || prefix.contains("*") || !ResourceLocation.isValidPath(prefix)) {
                    return null;
                }
                return new TicketCost(kind, MatchType.PREFIX, ns, prefix, count);
            }

            if (!ResourceLocation.isValidPath(path)) {
                return null;
            }

            return new TicketCost(kind, MatchType.EXACT, ns, path, count);
        }

        public boolean isWildcard() {
            return this.ticketKind != TicketKind.ITEM && this.matchType != MatchType.EXACT;
        }

        public boolean allowsTicketBag() {
            return this.ticketKind != TicketKind.ITEM && this.matchType == MatchType.EXACT;
        }

        public boolean matches(ResourceLocation id) {
            return switch (matchType) {
                case ANY -> true;
                case NAMESPACE -> id.getNamespace().equals(namespace);
                case PREFIX -> id.getNamespace().equals(namespace) && id.getPath().startsWith(pathPattern);
                case EXACT -> id.getNamespace().equals(namespace) && id.getPath().equals(pathPattern);
            };
        }

        public ItemStack createDisplayStack() {
            int displayCount = Math.min(count, 99);
            if (ticketKind == TicketKind.ITEM) {
                ResourceLocation itemId = ResourceLocation.fromNamespaceAndPath(namespace, pathPattern);
                Item item = BuiltInRegistries.ITEM.getOptional(itemId).orElse(Items.BARRIER);
                return new ItemStack(item, displayCount);
            }

            if (ticketKind == TicketKind.SPAWNER) {
                if (matchType == MatchType.EXACT) {
                    ResourceLocation entityId = ResourceLocation.fromNamespaceAndPath(namespace, pathPattern);
                    return SpawnerTicketItem.createTicket(ModItems.SPAWNER_TICKET.get(), entityId, displayCount);
                }
                return new ItemStack(ModItems.SPAWNER_TICKET.get(), displayCount);
            }

            if (matchType == MatchType.EXACT) {
                ResourceKey<LootTable> lootKey = ResourceKey.create(
                    Registries.LOOT_TABLE,
                    ResourceLocation.fromNamespaceAndPath(namespace, pathPattern)
                );
                ItemStack ticket = LootTicketItem.createTicketForTable(lootKey);
                ticket.setCount(displayCount);
                return ticket;
            }
            if (matchType == MatchType.PREFIX && (pathPattern.startsWith("entities/") || pathPattern.equals("entities"))) {
                return new ItemStack(ModItems.MOB_TICKET.get(), displayCount);
            }
            ItemStack generic = new ItemStack(ModItems.LOOT_TICKET.get());
            generic.setCount(displayCount);
            return generic;
        }

        public Component getDisplayName() {
            if (ticketKind == TicketKind.ITEM) {
                ResourceLocation itemId = ResourceLocation.fromNamespaceAndPath(namespace, pathPattern);
                return BuiltInRegistries.ITEM.getOptional(itemId)
                    .map(Item::getDescription)
                    .orElseGet(() -> Component.literal(SpawnerTicketItem.formatEntityPath(itemId)));
            }

            if (ticketKind == TicketKind.SPAWNER) {
                return switch (matchType) {
                    case ANY -> Component.translatable("gui.loottickets.cost.spawner_any");
                    case NAMESPACE -> namespace.equals("minecraft")
                        ? Component.translatable("gui.loottickets.cost.spawner_vanilla")
                        : Component.translatable("gui.loottickets.cost.spawner_namespace", formatWord(namespace));
                    case PREFIX -> {
                        String cleanPrefix = pathPattern.endsWith("/")
                            ? pathPattern.substring(0, pathPattern.length() - 1)
                            : pathPattern;
                        ResourceLocation fakeLoc = ResourceLocation.fromNamespaceAndPath(namespace, cleanPrefix);
                        yield Component.translatable("gui.loottickets.cost.spawner_prefix", SpawnerTicketItem.formatEntityPath(fakeLoc));
                    }
                    case EXACT -> {
                        ResourceLocation loc = ResourceLocation.fromNamespaceAndPath(namespace, pathPattern);
                        yield Component.translatable("gui.loottickets.cost.spawner_exact", SpawnerTicketItem.getEntityDisplayName(loc));
                    }
                };
            }

            return switch (matchType) {
                case ANY -> Component.translatable("gui.loottickets.cost.any");
                case NAMESPACE -> namespace.equals("minecraft")
                    ? Component.translatable("gui.loottickets.cost.vanilla")
                    : Component.translatable("gui.loottickets.cost.namespace", formatWord(namespace));
                case PREFIX -> {
                    String cleanPrefix = pathPattern.endsWith("/")
                        ? pathPattern.substring(0, pathPattern.length() - 1)
                        : pathPattern;
                    if (cleanPrefix.equals("chests")) {
                        yield Component.translatable("gui.loottickets.cost.chest_any");
                    }
                    if (cleanPrefix.startsWith("chests/")) {
                        ResourceLocation fakeLoc = ResourceLocation.fromNamespaceAndPath(namespace, cleanPrefix);
                        yield Component.translatable("gui.loottickets.cost.chest_prefix", LootTicketItem.formatLootTablePath(fakeLoc));
                    }
                    if (cleanPrefix.equals("entities")) {
                        yield Component.translatable("gui.loottickets.cost.mob_any");
                    }
                    if (cleanPrefix.startsWith("entities/")) {
                        ResourceLocation fakeLoc = ResourceLocation.fromNamespaceAndPath(namespace, cleanPrefix);
                        yield Component.translatable("gui.loottickets.cost.mob_prefix", LootTicketItem.formatLootTablePath(fakeLoc));
                    }
                    ResourceLocation fakeLoc = ResourceLocation.fromNamespaceAndPath(namespace, cleanPrefix);
                    yield Component.translatable("gui.loottickets.cost.prefix", LootTicketItem.formatLootTablePath(fakeLoc));
                }
                case EXACT -> {
                    ResourceLocation loc = ResourceLocation.fromNamespaceAndPath(namespace, pathPattern);
                    yield Component.translatable("gui.loottickets.cost.exact", LootTicketItem.formatLootTablePath(loc));
                }
            };
        }

        private static String formatWord(String input) {
            if (input.isEmpty()) {
                return input;
            }
            return Character.toUpperCase(input.charAt(0)) + input.substring(1);
        }
    }

    private static boolean isPositiveInt(String s) {
        if (s == null || s.isEmpty()) {
            return false;
        }
        try {
            return Integer.parseInt(s) > 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
