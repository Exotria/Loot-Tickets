package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.catalog.CatalogKey;
import com.leclowndu93150.loottickets.catalog.DimensionCatalogRegistry;
import com.leclowndu93150.loottickets.catalog.PlayerCatalogData;
import com.leclowndu93150.loottickets.item.TicketBagItem;
import com.leclowndu93150.loottickets.network.ModNetworking;
import com.leclowndu93150.loottickets.registry.ModAttachments;
import com.leclowndu93150.loottickets.registry.ModBlocks;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import com.leclowndu93150.loottickets.registry.ModItems;
import com.leclowndu93150.loottickets.registry.ModMenuTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Container menu for the lectern-style Loot Catalog. Provides a museum turn-in slot accepting
 * loose Loot/Spawner Tickets or a Ticket Bag, with safe 'Catalog New (1 each)' and 'Feed Blueprints'
 * operations (both respecting locked bag slots) plus 100% dimension Trophy claiming.
 */
public class LootCatalogMenu extends AbstractContainerMenu {

    public static final int TURN_IN_SLOT_X = 12;
    public static final int TURN_IN_SLOT_Y = 126;
    public static final int PLAYER_INV_X = 44;
    public static final int PLAYER_INV_Y = 154;
    public static final int HOTBAR_Y = 212;

    private final ContainerLevelAccess access;
    private final SimpleContainer turnInContainer;

    public LootCatalogMenu(int containerId, Inventory playerInventory, ContainerLevelAccess access) {
        super(ModMenuTypes.LOOT_CATALOG_MENU.get(), containerId);
        this.access = access;
        this.turnInContainer = new SimpleContainer(1);

        // Slot 0: Museum turn-in slot (tickets or Ticket Bag)
        this.addSlot(new Slot(turnInContainer, 0, TURN_IN_SLOT_X, TURN_IN_SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return isTurnInEligible(stack);
            }
        });

        // Player inventory (3x9)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(
                    playerInventory,
                    col + row * 9 + 9,
                    PLAYER_INV_X + col * 18,
                    PLAYER_INV_Y + row * 18
                ));
            }
        }

        // Player hotbar (1x9)
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(
                playerInventory,
                col,
                PLAYER_INV_X + col * 18,
                HOTBAR_Y
            ));
        }
    }

    public static boolean isTurnInEligible(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.is(ModItems.TICKET_BAG.get()) || CatalogKey.fromStack(stack) != null;
    }

    public ItemStack getTurnInStack() {
        return turnInContainer.getItem(0);
    }

    /**
     * Turns in 1 of each undiscovered ticket from the museum slot (or unlocked slots of an inserted Ticket Bag).
     */
    public void handleCatalogNew(ServerPlayer player) {
        processTurnIn(player, false);
    }

    /**
     * Tops off tickets in the museum slot (or unlocked slots of an inserted Ticket Bag) up to their blueprint threshold.
     */
    public void handleFeedBlueprints(ServerPlayer player) {
        processTurnIn(player, true);
    }

    private void processTurnIn(ServerPlayer player, boolean feedToBlueprint) {
        ItemStack stack = turnInContainer.getItem(0);
        if (stack.isEmpty()) {
            player.displayClientMessage(
                Component.translatable("message.loottickets.catalog.insert_first")
                    .withStyle(ChatFormatting.YELLOW),
                true
            );
            return;
        }

        PlayerCatalogData data = player.getData(ModAttachments.PLAYER_CATALOG);
        Map<CatalogKey, Integer> additions = new LinkedHashMap<>();
        int newlyDiscovered = 0;
        int blueprintsUnlocked = 0;
        int totalConsumed = 0;

        if (stack.is(ModItems.TICKET_BAG.get())) {
            ItemContainerContents contents = stack.get(ModDataComponents.BAG_CONTENTS.get());
            if (contents != null) {
                List<ItemStack> items = new ArrayList<>();
                for (int i = 0; i < contents.getSlots(); i++) {
                    items.add(contents.getStackInSlot(i).copy());
                }
                boolean bagModified = false;

                for (int i = 0; i < items.size(); i++) {
                    if (TicketBagItem.isSlotLocked(stack, i)) {
                        continue;
                    }
                    ItemStack slotStack = items.get(i);
                    CatalogKey key = CatalogKey.fromStack(slotStack);
                    if (key == null) {
                        continue;
                    }
                    int already = data.getTurnInCount(key) + additions.getOrDefault(key, 0);
                    int target = feedToBlueprint ? key.getBlueprintThreshold() : 1;
                    int needed = target - already;
                    if (needed <= 0) {
                        continue;
                    }
                    int take = Math.min(slotStack.getCount(), needed);
                    if (take <= 0) {
                        continue;
                    }
                    if (already <= 0) {
                        newlyDiscovered++;
                    }
                    if (already < key.getBlueprintThreshold() && already + take >= key.getBlueprintThreshold()) {
                        blueprintsUnlocked++;
                    }
                    slotStack.shrink(take);
                    if (slotStack.isEmpty()) {
                        items.set(i, ItemStack.EMPTY);
                        TicketBagItem.setSlotLocked(stack, i, false);
                    }
                    additions.merge(key, take, Integer::sum);
                    totalConsumed += take;
                    bagModified = true;
                }

                if (bagModified) {
                    stack.set(ModDataComponents.BAG_CONTENTS.get(), ItemContainerContents.fromItems(items));
                    turnInContainer.setChanged();
                }
            }
        } else {
            CatalogKey key = CatalogKey.fromStack(stack);
            if (key != null) {
                int already = data.getTurnInCount(key);
                int target = feedToBlueprint ? key.getBlueprintThreshold() : 1;
                int needed = target - already;
                if (needed > 0) {
                    int take = Math.min(stack.getCount(), needed);
                    if (take > 0) {
                        if (already <= 0) {
                            newlyDiscovered++;
                        }
                        if (already < key.getBlueprintThreshold() && already + take >= key.getBlueprintThreshold()) {
                            blueprintsUnlocked++;
                        }
                        stack.shrink(take);
                        if (stack.isEmpty()) {
                            turnInContainer.setItem(0, ItemStack.EMPTY);
                        } else {
                            turnInContainer.setChanged();
                        }
                        additions.put(key, take);
                        totalConsumed += take;
                    }
                }
            }
        }

        if (totalConsumed <= 0) {
            player.displayClientMessage(
                Component.translatable(
                    feedToBlueprint
                        ? "message.loottickets.catalog.nothing_to_feed"
                        : "message.loottickets.catalog.nothing_new"
                ).withStyle(ChatFormatting.GRAY),
                true
            );
            return;
        }

        PlayerCatalogData updated = data.withAddedTurnIns(additions);

        // Award discovery milestone Glimmering Gelatin (every N unique discoveries)
        int milestoneGelatin = 0;
        int perGelatin = Config.catalogDiscoveriesPerGelatin;
        if (perGelatin > 0) {
            int earnedMilestones = updated.totalDiscoveries() / perGelatin;
            int newMilestones = earnedMilestones - updated.claimedDiscoveryMilestones();
            if (newMilestones > 0) {
                milestoneGelatin = newMilestones;
                updated = updated.withClaimedDiscoveryMilestones(earnedMilestones);
                giveOrDrop(player, new ItemStack(ModItems.GLIMMERING_GELATIN.get(), milestoneGelatin));
            }
        }

        player.setData(ModAttachments.PLAYER_CATALOG, updated);

        // Celebratory XP & sounds
        int xpReward = newlyDiscovered * 15 + Math.max(0, totalConsumed - newlyDiscovered) * 2;
        if (xpReward > 0) {
            player.giveExperiencePoints(xpReward);
        }
        player.level().playSound(
            null, player.blockPosition(),
            SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS,
            0.8F, 1.05F
        );
        if (milestoneGelatin > 0 || blueprintsUnlocked > 0) {
            player.level().playSound(
                null, player.blockPosition(),
                SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS,
                0.75F, 1.15F
            );
        } else {
            player.level().playSound(
                null, player.blockPosition(),
                SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS,
                0.75F, 1.15F
            );
        }

        if (milestoneGelatin > 0) {
            player.displayClientMessage(
                Component.translatable(
                    "message.loottickets.catalog.turned_in_milestone",
                    totalConsumed, newlyDiscovered, milestoneGelatin
                ).withStyle(ChatFormatting.LIGHT_PURPLE),
                true
            );
        } else if (blueprintsUnlocked > 0) {
            player.displayClientMessage(
                Component.translatable(
                    "message.loottickets.catalog.turned_in_blueprints",
                    totalConsumed, blueprintsUnlocked
                ).withStyle(ChatFormatting.GREEN),
                true
            );
        } else {
            player.displayClientMessage(
                Component.translatable(
                    "message.loottickets.catalog.turned_in",
                    totalConsumed, newlyDiscovered
                ).withStyle(ChatFormatting.AQUA),
                true
            );
        }

        ModNetworking.sendCatalogToPlayer(player);
        this.broadcastChanges();
    }

    /**
     * Claims the 100% completion Dimensional Trophy (and fallback rewards for modded dimensions)
     * for {@code dimensionId} if the player has discovered every ticket in that dimension.
     */
    public void handleClaimTrophy(ServerPlayer player, ResourceLocation dimensionId) {
        if (dimensionId == null) {
            return;
        }
        DimensionCatalogRegistry.DimensionCatalog catalog = DimensionCatalogRegistry.getCatalog(dimensionId);
        if (catalog == null || catalog.entries().isEmpty()) {
            return;
        }

        PlayerCatalogData data = player.getData(ModAttachments.PLAYER_CATALOG);
        if (data.hasClaimedDimension(dimensionId)) {
            player.displayClientMessage(
                Component.translatable("message.loottickets.catalog.already_claimed")
                    .withStyle(ChatFormatting.GRAY),
                true
            );
            return;
        }

        for (CatalogKey key : catalog.entries()) {
            if (!data.isDiscovered(key)) {
                player.displayClientMessage(
                    Component.translatable("message.loottickets.catalog.not_complete")
                        .withStyle(ChatFormatting.YELLOW),
                    true
                );
                return;
            }
        }

        PlayerCatalogData updated = data.withClaimedDimension(dimensionId);
        player.setData(ModAttachments.PLAYER_CATALOG, updated);

        ItemStack trophyStack;
        boolean isModdedDim = false;
        if (DimensionCatalogRegistry.OVERWORLD.equals(dimensionId)) {
            trophyStack = new ItemStack(ModBlocks.OVERWORLD_TROPHY_ITEM.get());
        } else if (DimensionCatalogRegistry.NETHER.equals(dimensionId)) {
            trophyStack = new ItemStack(ModBlocks.NETHER_TROPHY_ITEM.get());
        } else if (DimensionCatalogRegistry.END.equals(dimensionId)) {
            trophyStack = new ItemStack(ModBlocks.END_TROPHY_ITEM.get());
        } else {
            isModdedDim = true;
            trophyStack = new ItemStack(ModBlocks.MODDED_DIMENSION_TROPHY_ITEM.get());
            trophyStack.set(
                net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                Component.translatable(
                    "block.loottickets.modded_dimension_trophy.named",
                    DimensionCatalogRegistry.formatDimensionName(dimensionId)
                ).withStyle(ChatFormatting.AQUA)
            );
        }
        giveOrDrop(player, trophyStack);

        if (isModdedDim) {
            for (String entry : Config.moddedTrophyFallbackRewards) {
                ItemStack reward = parseFallbackReward(entry);
                if (!reward.isEmpty()) {
                    giveOrDrop(player, reward);
                }
            }
        }

        player.level().playSound(
            null, player.blockPosition(),
            SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS,
            0.9F, 1.0F
        );
        player.displayClientMessage(
            Component.translatable(
                "message.loottickets.catalog.trophy_claimed",
                DimensionCatalogRegistry.formatDimensionName(dimensionId)
            ).withStyle(ChatFormatting.GOLD),
            true
        );

        ModNetworking.sendCatalogToPlayer(player);
    }

    private static ItemStack parseFallbackReward(String raw) {
        int lastColon = raw.lastIndexOf(':');
        if (lastColon <= 0 || lastColon == raw.length() - 1) {
            return ItemStack.EMPTY;
        }
        ResourceLocation itemId = ResourceLocation.tryParse(raw.substring(0, lastColon));
        if (itemId == null || !BuiltInRegistries.ITEM.containsKey(itemId)) {
            return ItemStack.EMPTY;
        }
        try {
            int count = Math.max(1, Math.min(64, Integer.parseInt(raw.substring(lastColon + 1))));
            Item item = BuiltInRegistries.ITEM.get(itemId);
            return new ItemStack(item, count);
        } catch (NumberFormatException e) {
            return ItemStack.EMPTY;
        }
    }

    private static void giveOrDrop(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack slotStack = slot.getItem();
        ItemStack copy = slotStack.copy();

        if (index == 0) {
            if (!this.moveItemStackTo(slotStack, 1, 37, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (isTurnInEligible(slotStack)) {
                if (!this.moveItemStackTo(slotStack, 0, 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (index < 28) {
                if (!this.moveItemStackTo(slotStack, 28, 37, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.moveItemStackTo(slotStack, 1, 28, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (slotStack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.access.execute((level, pos) -> this.clearContainer(player, this.turnInContainer));
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(this.access, player, ModBlocks.LOOT_CATALOG.get());
    }
}
