package com.leclowndu93150.loottickets.prize;

import com.leclowndu93150.loottickets.component.LootTicketData;
import com.leclowndu93150.loottickets.item.LootTicketItem;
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

    public ItemStack createOutputStack(HolderLookup.Provider registries) {
        return output.createStack(registries);
    }

    public boolean canAfford(ItemStack inputStack) {
        if (inputStack.isEmpty() || costs.isEmpty()) {
            return false;
        }

        Map<ResourceLocation, Integer> available = extractTicketCounts(inputStack);
        if (available.isEmpty()) {
            return false;
        }

        List<TicketCost> sortedCosts = getCostsBySpecificity();
        for (TicketCost cost : sortedCosts) {
            int remaining = cost.count();
            for (Map.Entry<ResourceLocation, Integer> entry : available.entrySet()) {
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
            if (remaining > 0) {
                return false;
            }
        }

        return true;
    }

    public boolean consumeTickets(ItemStack inputStack) {
        if (!canAfford(inputStack)) {
            return false;
        }

        if (inputStack.is(ModItems.LOOT_TICKET.get())) {
            int totalNeeded = 0;
            for (TicketCost cost : costs) {
                totalNeeded += cost.count();
            }
            inputStack.shrink(totalNeeded);
            return true;
        }

        if (inputStack.is(ModItems.TICKET_BAG.get())) {
            ItemContainerContents contents = inputStack.get(ModDataComponents.BAG_CONTENTS.get());
            if (contents == null) {
                return false;
            }

            List<ItemStack> bagItems = new ArrayList<>(TicketBagItem.CONTAINER_SIZE);
            for (int i = 0; i < TicketBagItem.CONTAINER_SIZE; i++) {
                if (i < contents.getSlots()) {
                    bagItems.add(contents.getStackInSlot(i).copy());
                } else {
                    bagItems.add(ItemStack.EMPTY);
                }
            }

            List<TicketCost> sortedCosts = getCostsBySpecificity();
            for (TicketCost cost : sortedCosts) {
                int remaining = cost.count();
                for (ItemStack slotStack : bagItems) {
                    if (remaining <= 0) {
                        break;
                    }
                    if (!slotStack.isEmpty() && slotStack.is(ModItems.LOOT_TICKET.get())) {
                        LootTicketData data = slotStack.get(ModDataComponents.LOOT_TICKET_DATA.get());
                        if (data != null && cost.matches(data.lootTable().location())) {
                            int take = Math.min(remaining, slotStack.getCount());
                            slotStack.shrink(take);
                            remaining -= take;
                        }
                    }
                }
                if (remaining > 0) {
                    return false;
                }
            }

            inputStack.set(ModDataComponents.BAG_CONTENTS.get(), ItemContainerContents.fromItems(bagItems));
            return true;
        }

        return false;
    }

    public static Map<ResourceLocation, Integer> extractTicketCounts(ItemStack inputStack) {
        Map<ResourceLocation, Integer> counts = new LinkedHashMap<>();
        if (inputStack.isEmpty()) {
            return counts;
        }

        if (inputStack.is(ModItems.LOOT_TICKET.get())) {
            LootTicketData data = inputStack.get(ModDataComponents.LOOT_TICKET_DATA.get());
            if (data != null) {
                counts.merge(data.lootTable().location(), inputStack.getCount(), Integer::sum);
            }
        } else if (inputStack.is(ModItems.TICKET_BAG.get())) {
            ItemContainerContents contents = inputStack.get(ModDataComponents.BAG_CONTENTS.get());
            if (contents != null) {
                for (int i = 0; i < contents.getSlots(); i++) {
                    ItemStack slotStack = contents.getStackInSlot(i);
                    if (!slotStack.isEmpty() && slotStack.is(ModItems.LOOT_TICKET.get())) {
                        LootTicketData data = slotStack.get(ModDataComponents.LOOT_TICKET_DATA.get());
                        if (data != null) {
                            counts.merge(data.lootTable().location(), slotStack.getCount(), Integer::sum);
                        }
                    }
                }
            }
        }

        return counts;
    }

    public static int countMatchingTickets(TicketCost cost, ItemStack inputStack) {
        int total = 0;
        for (Map.Entry<ResourceLocation, Integer> entry : extractTicketCounts(inputStack).entrySet()) {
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

    public enum OutputType {
        ITEM,
        TICKET,
        ENCHANTED_BOOK;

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

            if (body.startsWith("ticket:")) {
                type = OutputType.TICKET;
                body = body.substring("ticket:".length());
            } else if (body.startsWith("enchanted_book:")) {
                type = OutputType.ENCHANTED_BOOK;
                body = body.substring("enchanted_book:".length());
            }

            int amount = 1;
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

            int maxAmount = type == OutputType.ENCHANTED_BOOK ? 255 : 64;
            if (amount < 1 || amount > maxAmount) {
                return null;
            }

            ResourceLocation id = ResourceLocation.tryParse(body);
            if (id == null) {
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
                    ItemStack ticket = LootTicketItem.createTicket(ModItems.LOOT_TICKET.get(), lootKey);
                    ticket.setCount(Math.min(amount, ticket.getMaxStackSize()));
                    yield ticket;
                }
                case ENCHANTED_BOOK -> registries.lookup(Registries.ENCHANTMENT)
                    .flatMap(reg -> reg.get(ResourceKey.create(Registries.ENCHANTMENT, targetId)))
                    .map(holder -> EnchantedBookItem.createForEnchantment(new EnchantmentInstance(holder, amount)))
                    .orElse(ItemStack.EMPTY);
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

    public record TicketCost(MatchType matchType, String namespace, String pathPattern, int count) {

        public static final StreamCodec<RegistryFriendlyByteBuf, TicketCost> STREAM_CODEC = StreamCodec.composite(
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

            if (body.equals("*") || body.equalsIgnoreCase("any")) {
                return new TicketCost(MatchType.ANY, "", "", count);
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
                return new TicketCost(MatchType.NAMESPACE, ns, "", count);
            }

            if (path.endsWith("*")) {
                String prefix = path.substring(0, path.length() - 1);
                if (prefix.isEmpty() || prefix.contains("*") || !ResourceLocation.isValidPath(prefix)) {
                    return null;
                }
                return new TicketCost(MatchType.PREFIX, ns, prefix, count);
            }

            if (!ResourceLocation.isValidPath(path)) {
                return null;
            }

            return new TicketCost(MatchType.EXACT, ns, path, count);
        }

        public boolean matches(ResourceLocation lootTable) {
            return switch (matchType) {
                case ANY -> true;
                case NAMESPACE -> lootTable.getNamespace().equals(namespace);
                case PREFIX -> lootTable.getNamespace().equals(namespace) && lootTable.getPath().startsWith(pathPattern);
                case EXACT -> lootTable.getNamespace().equals(namespace) && lootTable.getPath().equals(pathPattern);
            };
        }

        public ItemStack createDisplayStack() {
            int displayCount = Math.min(count, 99);
            if (matchType == MatchType.EXACT) {
                ResourceKey<LootTable> lootKey = ResourceKey.create(
                    Registries.LOOT_TABLE,
                    ResourceLocation.fromNamespaceAndPath(namespace, pathPattern)
                );
                ItemStack ticket = LootTicketItem.createTicket(ModItems.LOOT_TICKET.get(), lootKey);
                ticket.setCount(displayCount);
                return ticket;
            }
            ItemStack generic = new ItemStack(ModItems.LOOT_TICKET.get());
            generic.setCount(displayCount);
            return generic;
        }

        public Component getDisplayName() {
            return switch (matchType) {
                case ANY -> Component.translatable("gui.loottickets.cost.any");
                case NAMESPACE -> namespace.equals("minecraft")
                    ? Component.translatable("gui.loottickets.cost.vanilla")
                    : Component.translatable("gui.loottickets.cost.namespace", formatWord(namespace));
                case PREFIX -> {
                    String cleanPrefix = pathPattern.endsWith("/")
                        ? pathPattern.substring(0, pathPattern.length() - 1)
                        : pathPattern;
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
