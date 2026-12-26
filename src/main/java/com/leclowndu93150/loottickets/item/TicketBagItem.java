package com.leclowndu93150.loottickets.item;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.component.LootTicketData;
import com.leclowndu93150.loottickets.component.SpawnerTicketData;
import com.leclowndu93150.loottickets.item.container.TicketBagMenu;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import com.leclowndu93150.loottickets.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class TicketBagItem extends Item {

    public static final int SLOTS_PER_PAGE = 54;
    public static final int PAGE_COUNT = Category.values().length;
    public static final int CONTAINER_SIZE = SLOTS_PER_PAGE * PAGE_COUNT; // 162 slots (3 category pages x 54, under 256 max)

    public enum Category {
        CHESTS(0, "gui.loottickets.ticket_bag.tab.chests", "gui.loottickets.ticket_bag.tab.chests.full", true),
        MOBS(1, "gui.loottickets.ticket_bag.tab.mobs", "gui.loottickets.ticket_bag.tab.mobs.full", true),
        SPAWNERS(2, "gui.loottickets.ticket_bag.tab.spawners", "gui.loottickets.ticket_bag.tab.spawners.full", false);

        public final int pageIndex;
        public final String tabKey;
        public final String fullKey;
        public final boolean redeemable;

        Category(int pageIndex, String tabKey, String fullKey, boolean redeemable) {
            this.pageIndex = pageIndex;
            this.tabKey = tabKey;
            this.fullKey = fullKey;
            this.redeemable = redeemable;
        }

        public int startSlot() {
            return pageIndex * SLOTS_PER_PAGE;
        }

        public int endSlot() {
            return startSlot() + SLOTS_PER_PAGE;
        }

        public int bitMask() {
            return 1 << pageIndex;
        }

        public static int defaultRedeemMask() {
            int mask = 0;
            for (Category category : values()) {
                if (category.redeemable) {
                    mask |= category.bitMask();
                }
            }
            return mask;
        }

        public static List<Category> redeemableCategories() {
            List<Category> list = new ArrayList<>();
            for (Category category : values()) {
                if (category.redeemable) {
                    list.add(category);
                }
            }
            return list;
        }

        public static Category byIndex(int index) {
            Category[] values = values();
            return values[Math.max(0, Math.min(values.length - 1, index))];
        }
    }

    public TicketBagItem(Properties properties) {
        super(properties);
    }

    @org.jetbrains.annotations.Nullable
    public static Category getCategory(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        if (stack.is(ModItems.SPAWNER_TICKET.get()) && stack.has(ModDataComponents.SPAWNER_TICKET_DATA.get())) {
            return Category.SPAWNERS;
        }
        if (LootTicketItem.isAnyLootTicket(stack)) {
            LootTicketData data = stack.get(ModDataComponents.LOOT_TICKET_DATA.get());
            if (data != null) {
                String path = data.lootTable().location().getPath();
                return (path.startsWith("entities/") || path.contains("/entities/"))
                    ? Category.MOBS
                    : Category.CHESTS;
            }
        }
        return null;
    }

    public static boolean isValidBagTicket(ItemStack stack) {
        return getCategory(stack) != null;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            int slotIndex = hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : -1;
            serverPlayer.openMenu(new SimpleMenuProvider(
                (containerId, playerInventory, p) -> new TicketBagMenu(containerId, playerInventory, stack, slotIndex),
                Component.translatable("container.loottickets.ticket_bag")
            ), buf -> buf.writeInt(slotIndex));
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private record TooltipEntry(String label, Category category) {}

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        ItemContainerContents contents = stack.get(ModDataComponents.BAG_CONTENTS.get());

        int totalTickets = 0;
        int usedSlots = 0;
        int[] categorySlots = new int[Category.values().length];
        Map<TooltipEntry, Integer> ticketCounts = new LinkedHashMap<>();

        Set<Integer> lockedSlots = getLockedSlots(stack);
        int lockedNonEmptyCount = 0;

        if (contents != null) {
            for (int i = 0; i < contents.getSlots(); i++) {
                ItemStack slotStack = contents.getStackInSlot(i);
                if (!slotStack.isEmpty()) {
                    totalTickets += slotStack.getCount();
                    usedSlots++;
                    if (lockedSlots.contains(i)) {
                        lockedNonEmptyCount++;
                    }

                    Category cat = getCategory(slotStack);
                    if (cat != null) {
                        categorySlots[cat.pageIndex]++;
                    }

                    LootTicketData lootData = slotStack.get(ModDataComponents.LOOT_TICKET_DATA.get());
                    if (lootData != null) {
                        String tableName = formatLootTableName(lootData.lootTable().location().getPath());
                        ticketCounts.merge(new TooltipEntry(tableName, cat != null ? cat : Category.CHESTS), slotStack.getCount(), Integer::sum);
                    } else {
                        SpawnerTicketData spawnerData = slotStack.get(ModDataComponents.SPAWNER_TICKET_DATA.get());
                        if (spawnerData != null) {
                            String mobName = SpawnerTicketItem.getEntityDisplayName(spawnerData.entityType()).getString() + " Spawner";
                            ticketCounts.merge(new TooltipEntry(mobName, Category.SPAWNERS), slotStack.getCount(), Integer::sum);
                        }
                    }
                }
            }
        }

        // Show overall capacity bar
        float fillPercent = (float) usedSlots / CONTAINER_SIZE;
        ChatFormatting capacityColor = fillPercent >= 1.0f ? ChatFormatting.RED :
                                        fillPercent >= 0.75f ? ChatFormatting.YELLOW : ChatFormatting.GREEN;
        var capacityLine = Component.literal(String.format("%d/%d slots ", usedSlots, CONTAINER_SIZE))
                .withStyle(capacityColor)
                .append(Component.literal("(" + totalTickets + " tickets)").withStyle(ChatFormatting.GRAY));
        if (lockedNonEmptyCount > 0) {
            capacityLine.append(Component.literal(" (" + lockedNonEmptyCount + " locked)").withStyle(ChatFormatting.GOLD));
        }
        tooltipComponents.add(capacityLine);

        // Show per-category slot usage
        tooltipComponents.add(Component.literal("Chests: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(categorySlots[Category.CHESTS.pageIndex] + "/" + SLOTS_PER_PAGE).withStyle(ChatFormatting.AQUA))
                .append(Component.literal("  Mobs: ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(categorySlots[Category.MOBS.pageIndex] + "/" + SLOTS_PER_PAGE).withStyle(ChatFormatting.GOLD))
                .append(Component.literal("  Spawners: ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(categorySlots[Category.SPAWNERS.pageIndex] + "/" + SLOTS_PER_PAGE).withStyle(ChatFormatting.LIGHT_PURPLE)));

        if (!ticketCounts.isEmpty()) {
            tooltipComponents.add(Component.empty());

            // Show up to 5 ticket types, sorted by count
            List<Map.Entry<TooltipEntry, Integer>> sorted = ticketCounts.entrySet().stream()
                    .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
                    .limit(5)
                    .toList();

            for (var entry : sorted) {
                ChatFormatting labelColor = switch (entry.getKey().category()) {
                    case SPAWNERS -> ChatFormatting.LIGHT_PURPLE;
                    case MOBS -> ChatFormatting.GOLD;
                    case CHESTS -> ChatFormatting.AQUA;
                };
                tooltipComponents.add(Component.literal(" " + entry.getValue() + "x ")
                        .withStyle(ChatFormatting.WHITE)
                        .append(Component.literal(entry.getKey().label()).withStyle(labelColor)));
            }

            int remaining = ticketCounts.size() - 5;
            if (remaining > 0) {
                tooltipComponents.add(Component.literal(" +" + remaining + " more types...")
                        .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
        }

        if (!net.neoforged.fml.ModList.get().isLoaded("curios")) {
            tooltipComponents.add(Component.translatable("tooltip.loottickets.curios_missing.ticket_bag")
                    .withStyle(ChatFormatting.YELLOW));
        }

        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }

    public static Set<Integer> getLockedSlots(ItemStack bagStack) {
        List<Integer> raw = bagStack.get(ModDataComponents.BAG_LOCKED_SLOTS.get());
        if (raw == null || raw.isEmpty()) {
            return Collections.emptySet();
        }
        Set<Integer> locked = new LinkedHashSet<>();
        for (Integer idx : raw) {
            if (idx != null && idx >= 0 && idx < CONTAINER_SIZE) {
                locked.add(idx);
            }
        }
        return locked;
    }

    public static boolean isSlotLocked(ItemStack bagStack, int slotIndex) {
        if (slotIndex < 0 || slotIndex >= CONTAINER_SIZE) {
            return false;
        }
        List<Integer> raw = bagStack.get(ModDataComponents.BAG_LOCKED_SLOTS.get());
        return raw != null && raw.contains(slotIndex);
    }

    public static void setLockedSlots(ItemStack bagStack, Set<Integer> locked) {
        if (locked == null || locked.isEmpty()) {
            bagStack.remove(ModDataComponents.BAG_LOCKED_SLOTS.get());
            return;
        }
        List<Integer> cleaned = locked.stream()
            .filter(idx -> idx != null && idx >= 0 && idx < CONTAINER_SIZE)
            .distinct()
            .sorted()
            .toList();
        if (cleaned.isEmpty()) {
            bagStack.remove(ModDataComponents.BAG_LOCKED_SLOTS.get());
        } else {
            bagStack.set(ModDataComponents.BAG_LOCKED_SLOTS.get(), cleaned);
        }
    }

    public static void setSlotLocked(ItemStack bagStack, int slotIndex, boolean locked) {
        if (slotIndex < 0 || slotIndex >= CONTAINER_SIZE) {
            return;
        }
        Set<Integer> updated = new LinkedHashSet<>(getLockedSlots(bagStack));
        boolean changed = locked ? updated.add(slotIndex) : updated.remove(slotIndex);
        if (changed) {
            setLockedSlots(bagStack, updated);
        }
    }

    public static boolean toggleSlotLocked(ItemStack bagStack, int slotIndex) {
        boolean next = !isSlotLocked(bagStack, slotIndex);
        setSlotLocked(bagStack, slotIndex, next);
        return next;
    }

    private static String formatLootTableName(String path) {
        String name = path;
        if (name.contains("/")) {
            name = name.substring(name.lastIndexOf('/') + 1);
        }

        String[] words = name.split("_");
        StringBuilder result = new StringBuilder();
        for (String word : words) {
            if (!word.isEmpty()) {
                if (result.length() > 0) result.append(" ");
                result.append(Character.toUpperCase(word.charAt(0)));
                if (word.length() > 1) result.append(word.substring(1));
            }
        }
        return result.toString();
    }

    public static int getTicketCount(ItemStack bagStack) {
        ItemContainerContents contents = bagStack.get(ModDataComponents.BAG_CONTENTS.get());
        if (contents == null) {
            return 0;
        }

        int count = 0;
        for (int i = 0; i < contents.getSlots(); i++) {
            ItemStack slotStack = contents.getStackInSlot(i);
            if (!slotStack.isEmpty()) {
                count += slotStack.getCount();
            }
        }
        return count;
    }

    public static int findFirstRedeemableLootTicketSlot(ItemStack bagStack) {
        return findFirstRedeemableLootTicketSlot(bagStack, Category.defaultRedeemMask());
    }

    public static int findFirstRedeemableLootTicketSlot(ItemStack bagStack, int categoryMask) {
        if (categoryMask == 0) {
            return -1;
        }
        ItemContainerContents contents = bagStack.get(ModDataComponents.BAG_CONTENTS.get());
        if (contents == null) {
            return -1;
        }

        for (int i = 0; i < contents.getSlots(); i++) {
            if (isSlotLocked(bagStack, i)) {
                continue;
            }
            ItemStack slotStack = contents.getStackInSlot(i);
            if (!slotStack.isEmpty() && LootTicketItem.isAnyLootTicket(slotStack)) {
                Category category = getCategory(slotStack);
                if (category == null || !category.redeemable || (categoryMask & category.bitMask()) == 0) {
                    continue;
                }
                LootTicketData data = slotStack.get(ModDataComponents.LOOT_TICKET_DATA.get());
                if (data != null && Config.isLootTableRedeemable(data.lootTable().location())) {
                    return i;
                }
            }
        }
        return -1;
    }

    public static boolean hasRedeemableLootTickets(ItemStack bagStack) {
        return findFirstRedeemableLootTicketSlot(bagStack) >= 0;
    }

    public static boolean hasRedeemableLootTickets(ItemStack bagStack, int categoryMask) {
        return findFirstRedeemableLootTicketSlot(bagStack, categoryMask) >= 0;
    }

    public static ItemStack getTicketInSlot(ItemStack bagStack, int slotIndex) {
        ItemContainerContents contents = bagStack.get(ModDataComponents.BAG_CONTENTS.get());
        if (contents == null || slotIndex < 0 || slotIndex >= contents.getSlots()) {
            return ItemStack.EMPTY;
        }
        return contents.getStackInSlot(slotIndex);
    }

    public static void removeOneFromSlot(ItemStack bagStack, int slotIndex) {
        ItemContainerContents contents = bagStack.get(ModDataComponents.BAG_CONTENTS.get());
        if (contents == null || slotIndex < 0 || slotIndex >= contents.getSlots()) {
            return;
        }

        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < contents.getSlots(); i++) {
            items.add(contents.getStackInSlot(i).copy());
        }

        ItemStack target = items.get(slotIndex);
        if (!target.isEmpty()) {
            target.shrink(1);
            if (target.isEmpty()) {
                setSlotLocked(bagStack, slotIndex, false);
            }
        }

        bagStack.set(ModDataComponents.BAG_CONTENTS.get(), ItemContainerContents.fromItems(items));
    }

    public static ItemStack getFirstTicket(ItemStack bagStack) {
        ItemContainerContents contents = bagStack.get(ModDataComponents.BAG_CONTENTS.get());
        if (contents == null) {
            return ItemStack.EMPTY;
        }

        for (int i = 0; i < contents.getSlots(); i++) {
            ItemStack slotStack = contents.getStackInSlot(i);
            if (!slotStack.isEmpty()) {
                return slotStack;
            }
        }
        return ItemStack.EMPTY;
    }

    public static void removeOneTicket(ItemStack bagStack) {
        ItemContainerContents contents = bagStack.get(ModDataComponents.BAG_CONTENTS.get());
        if (contents == null) {
            return;
        }

        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < contents.getSlots(); i++) {
            items.add(contents.getStackInSlot(i).copy());
        }

        for (int i = 0; i < items.size(); i++) {
            ItemStack slotStack = items.get(i);
            if (!slotStack.isEmpty()) {
                slotStack.shrink(1);
                if (slotStack.isEmpty()) {
                    setSlotLocked(bagStack, i, false);
                }
                break;
            }
        }

        bagStack.set(ModDataComponents.BAG_CONTENTS.get(), ItemContainerContents.fromItems(items));
    }
}
