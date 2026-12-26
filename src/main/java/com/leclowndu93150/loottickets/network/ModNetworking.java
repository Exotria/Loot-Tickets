package com.leclowndu93150.loottickets.network;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.block.RedemptionCenterMenu;
import com.leclowndu93150.loottickets.mixin.CompositeEntryBaseAccessor;
import com.leclowndu93150.loottickets.mixin.LootItemAccessor;
import com.leclowndu93150.loottickets.mixin.LootPoolAccessor;
import com.leclowndu93150.loottickets.mixin.LootPoolEntryContainerAccessor;
import com.leclowndu93150.loottickets.mixin.LootPoolSingletonContainerAccessor;
import com.leclowndu93150.loottickets.mixin.LootTableAccessor;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.CompositeEntryBase;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.predicates.InvertedLootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditions;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@EventBusSubscriber(modid = LootTickets.MODID, bus = EventBusSubscriber.Bus.MOD)
public class ModNetworking {

    @SubscribeEvent
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(LootTickets.MODID);

        registrar.playToClient(
            LootTableSyncPayload.TYPE,
            LootTableSyncPayload.STREAM_CODEC,
            (payload, context) -> {
                context.enqueueWork(() -> {
                    ClientLootTableCache.setLootTables(payload.lootTables());
                    ClientPacketHandler.onLootTablesReceived();
                });
            }
        );

        registrar.playToClient(
            LootTableStructuresSyncPayload.TYPE,
            LootTableStructuresSyncPayload.STREAM_CODEC,
            (payload, context) -> {
                context.enqueueWork(() -> {
                    ClientLootTableCache.setStructures(payload.structures());
                });
            }
        );

        registrar.playToClient(
            PrizeTradesSyncPayload.TYPE,
            PrizeTradesSyncPayload.STREAM_CODEC,
            (payload, context) -> {
                context.enqueueWork(() -> {
                    ClientPrizeTradeCache.set(
                        payload.enabled(),
                        payload.spawnerCraftingEnabled(),
                        payload.spawnerTradeCost(),
                        payload.mobToSpawnerEnabled(),
                        payload.mobToSpawnerCost(),
                        payload.structureBlockRedemptionEnabled(),
                        payload.crucibleLevelsPerBatch(),
                        payload.crucibleCursesPerBatch(),
                        payload.trades()
                    );
                    ClientPacketHandler.onPrizeTradesReceived();
                });
            }
        );

        registrar.playToServer(
            RedemptionCenterActionPayload.TYPE,
            RedemptionCenterActionPayload.STREAM_CODEC,
            (payload, context) -> {
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.containerMenu instanceof RedemptionCenterMenu menu
                            && menu.containerId == payload.containerId()
                            && payload.action() == RedemptionCenterActionPayload.ACTION_TOGGLE_BAG_CATEGORY) {
                        menu.toggleBagRedeemCategory(payload.value());
                    }
                });
            }
        );

        registrar.playToServer(
            PrizeCounterActionPayload.TYPE,
            PrizeCounterActionPayload.STREAM_CODEC,
            (payload, context) -> {
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.containerMenu instanceof com.leclowndu93150.loottickets.block.PrizeCounterMenu menu
                            && menu.containerId == payload.containerId()) {
                        menu.selectPrizeTrade(payload.tradeIndex());
                    }
                });
            }
        );

        registrar.playToServer(
            TrashHopperActionPayload.TYPE,
            TrashHopperActionPayload.STREAM_CODEC,
            (payload, context) -> {
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.containerMenu instanceof com.leclowndu93150.loottickets.block.TrashHopperMenu menu
                            && menu.containerId == payload.containerId()
                            && payload.action() == TrashHopperActionPayload.ACTION_CLEAR_FILTER) {
                        menu.clearFilter();
                    }
                });
            }
        );

        registrar.playToClient(
            CatalogSyncPayload.TYPE,
            CatalogSyncPayload.STREAM_CODEC,
            (payload, context) -> {
                context.enqueueWork(() -> {
                    ClientCatalogCache.set(payload);
                    ClientPacketHandler.onCatalogReceived();
                });
            }
        );

        registrar.playToServer(
            CatalogActionPayload.TYPE,
            CatalogActionPayload.STREAM_CODEC,
            (payload, context) -> {
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.containerMenu instanceof com.leclowndu93150.loottickets.block.LootCatalogMenu menu
                            && menu.containerId == payload.containerId()) {
                        switch (payload.action()) {
                            case CatalogActionPayload.ACTION_CATALOG_NEW -> menu.handleCatalogNew(serverPlayer);
                            case CatalogActionPayload.ACTION_FEED_BLUEPRINTS -> menu.handleFeedBlueprints(serverPlayer);
                            case CatalogActionPayload.ACTION_CLAIM_TROPHY ->
                                payload.dimensionId().ifPresent(dimId -> menu.handleClaimTrophy(serverPlayer, dimId));
                        }
                    }
                });
            }
        );

        registrar.playToServer(
            TicketPrinterActionPayload.TYPE,
            TicketPrinterActionPayload.STREAM_CODEC,
            (payload, context) -> {
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.containerMenu instanceof com.leclowndu93150.loottickets.block.TicketPrinterMenu menu
                            && menu.containerId == payload.containerId()) {
                        menu.handleSelectBlueprint(serverPlayer, payload.selectedBlueprint());
                    }
                });
            }
        );

        registrar.playToServer(
            UpdateGlowMarkerPayload.TYPE,
            UpdateGlowMarkerPayload.STREAM_CODEC,
            (payload, context) -> {
                context.enqueueWork(() -> {
                    if (!(context.player() instanceof ServerPlayer serverPlayer)) {
                        return;
                    }
                    net.minecraft.world.InteractionHand hand = payload.mainHand()
                        ? net.minecraft.world.InteractionHand.MAIN_HAND
                        : net.minecraft.world.InteractionHand.OFF_HAND;
                    net.minecraft.world.item.ItemStack held = serverPlayer.getItemInHand(hand);
                    boolean validMarker = held.is(com.leclowndu93150.loottickets.registry.ModItems.GLOW_MARKER.get())
                        || (held.is(com.leclowndu93150.loottickets.registry.ModItems.TICKET_EXTRACTOR.get())
                            && com.leclowndu93150.loottickets.item.TicketExtractorItem.getUpgrades(held).glowMarker());
                    if (!validMarker) {
                        return;
                    }

                    var clean = payload.data().sanitized();
                    if (payload.editPos().isPresent()) {
                        net.minecraft.core.BlockPos pos = payload.editPos().get();
                        if (!(serverPlayer.level() instanceof net.minecraft.server.level.ServerLevel serverLevel)
                                || !serverLevel.isLoaded(pos)
                                || serverPlayer.position().distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos)) > 100.0
                                || !serverLevel.mayInteract(serverPlayer, pos)) {
                            return;
                        }
                        net.minecraft.world.level.block.state.BlockState current = serverLevel.getBlockState(pos);
                        if (!(current.getBlock() instanceof com.leclowndu93150.loottickets.block.GlowMarkBlock)) {
                            return;
                        }
                        if (clean.isTextMode() && !clean.hasText()) {
                            serverPlayer.displayClientMessage(
                                net.minecraft.network.chat.Component.translatable("message.loottickets.glow_marker.empty_text")
                                    .withStyle(net.minecraft.ChatFormatting.YELLOW),
                                true
                            );
                            return;
                        }
                        net.minecraft.core.Direction facing = current.getValue(com.leclowndu93150.loottickets.block.GlowMarkBlock.FACING);
                        boolean waterlogged = current.getValue(com.leclowndu93150.loottickets.block.GlowMarkBlock.WATERLOGGED);
                        net.minecraft.core.Direction orientation = serverPlayer.getDirection();
                        if (serverLevel.getBlockEntity(pos) instanceof com.leclowndu93150.loottickets.block.GlowSymbolMarkBlockEntity symBe) {
                            orientation = symBe.getOrientation();
                        } else if (serverLevel.getBlockEntity(pos) instanceof com.leclowndu93150.loottickets.block.GlowTextMarkBlockEntity textBe) {
                            orientation = textBe.getOrientation();
                        }
                        com.leclowndu93150.loottickets.item.GlowMarkerItem.placeOrRepaintMark(
                            serverLevel, pos, facing, waterlogged, clean, orientation
                        );
                        com.leclowndu93150.loottickets.item.GlowMarkerItem.playMarkEffects(serverLevel, pos, facing);
                    }

                    held.set(
                        com.leclowndu93150.loottickets.registry.ModDataComponents.GLOW_MARKER_DATA.get(),
                        clean
                    );
                    com.leclowndu93150.loottickets.item.GlowMarkerItem.recordRecent(held, clean);
                });
            }
        );

        registrar.playToClient(
            TrailSplinePayload.TYPE,
            TrailSplinePayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> ClientPacketHandler.onTrailSplineReceived(payload))
        );

        registrar.playToClient(
            SunglassesVisionSyncPayload.TYPE,
            SunglassesVisionSyncPayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> ClientPacketHandler.onSunglassesVisionReceived(payload))
        );

        registrar.playToServer(
            UpdateWandGlassesPayload.TYPE,
            UpdateWandGlassesPayload.STREAM_CODEC,
            (payload, context) -> {
                context.enqueueWork(() -> {
                    if (!(context.player() instanceof ServerPlayer serverPlayer)) {
                        return;
                    }
                    net.minecraft.world.InteractionHand hand = payload.mainHand()
                        ? net.minecraft.world.InteractionHand.MAIN_HAND
                        : net.minecraft.world.InteractionHand.OFF_HAND;
                    net.minecraft.world.item.ItemStack held = serverPlayer.getItemInHand(hand);

                    payload.wandSettings().ifPresent(req -> {
                        if (held.is(com.leclowndu93150.loottickets.registry.ModItems.TICKET_EXTRACTOR.get())) {
                            var existing = com.leclowndu93150.loottickets.item.TicketExtractorItem.getUpgrades(held);
                            var updated = existing.withSettings(
                                req.activeMode(),
                                req.chestExtractionEnabled(),
                                req.brushEnabled(),
                                req.silkTouchEnabled(),
                                req.shearsEnabled()
                            );
                            com.leclowndu93150.loottickets.item.TicketExtractorItem.setUpgrades(held, updated);
                        }
                    });

                    payload.glassesSettings().ifPresent(req -> {
                        net.minecraft.world.item.ItemStack glassesStack = held.is(
                            com.leclowndu93150.loottickets.registry.ModItems.CHILLED_SUNGLASSES.get()
                        )
                            ? held
                            : com.leclowndu93150.loottickets.item.ChilledSunglassesItem.getEquippedSunglasses(serverPlayer);
                        if (!glassesStack.isEmpty()) {
                            var existing = com.leclowndu93150.loottickets.item.ChilledSunglassesItem.getUpgrades(glassesStack);
                            var updated = existing.withToggles(
                                req.nightVisionEnabled(),
                                req.mobOutlinesEnabled(),
                                req.chestVisionEnabled(),
                                req.chestVisionAllChests(),
                                req.structureSightEnabled(),
                                req.trailVisionEnabled(),
                                req.trailFollowForward()
                            );
                            com.leclowndu93150.loottickets.item.ChilledSunglassesItem.setUpgrades(glassesStack, updated);
                        }
                    });
                });
            }
        );

        registrar.playToServer(
            FriendermanSendPayload.TYPE,
            FriendermanSendPayload.STREAM_CODEC,
            (payload, context) -> {
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.containerMenu instanceof com.leclowndu93150.loottickets.block.FriendermanBoxMenu menu
                            && menu.containerId == payload.containerId()) {
                        menu.triggerSendHome(serverPlayer);
                    }
                });
            }
        );
    }

    public static void sendCatalogToPlayer(ServerPlayer player) {
        var playerData = player.getData(com.leclowndu93150.loottickets.registry.ModAttachments.PLAYER_CATALOG);
        PacketDistributor.sendToPlayer(player, new CatalogSyncPayload(
            com.leclowndu93150.loottickets.catalog.DimensionCatalogRegistry.getDimensionCatalogs(),
            playerData,
            Config.catalogChestBlueprintCost,
            Config.catalogMobBlueprintCost,
            Config.catalogSpawnerBlueprintCost,
            Config.catalogDiscoveriesPerGelatin,
            Config.printerGelatinCost
        ));
    }

    public static void syncCatalogToAll(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendCatalogToPlayer(player);
        }
    }

    public static void sendLootTableStructuresToPlayer(ServerPlayer player) {
        PacketDistributor.sendToPlayer(
            player,
            new LootTableStructuresSyncPayload(com.leclowndu93150.loottickets.util.LootTableStructureResolver.getResolvedStructures())
        );
    }

    public static void syncLootTableStructuresToAll(MinecraftServer server) {
        com.leclowndu93150.loottickets.catalog.DimensionCatalogRegistry.rebuild(server);
        LootTableStructuresSyncPayload payload = new LootTableStructuresSyncPayload(
            com.leclowndu93150.loottickets.util.LootTableStructureResolver.getResolvedStructures()
        );
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            PacketDistributor.sendToPlayer(player, payload);
            sendCatalogToPlayer(player);
        }
    }

    public static void sendPrizeTradesToPlayer(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new PrizeTradesSyncPayload(
            Config.enablePrizeTrades,
            Config.enableSpawnerCrafting,
            Config.spawnerTradeCost,
            Config.enableMobTicketSpawnerCrafting,
            Config.mobTicketSpawnerCost,
            Config.enableStructureBlockRedemption,
            Config.crucibleLevelsPerBatch,
            Config.crucibleCursesPerBatch,
            Config.prizeTrades
        ));
    }

    public static void syncPrizeTradesToAll(MinecraftServer server) {
        PrizeTradesSyncPayload payload = new PrizeTradesSyncPayload(
            Config.enablePrizeTrades,
            Config.enableSpawnerCrafting,
            Config.spawnerTradeCost,
            Config.enableMobTicketSpawnerCrafting,
            Config.mobTicketSpawnerCost,
            Config.enableStructureBlockRedemption,
            Config.crucibleLevelsPerBatch,
            Config.crucibleCursesPerBatch,
            Config.prizeTrades
        );
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    public static void sendLootTablesToPlayer(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;

        Map<ResourceLocation, List<LootTableSyncPayload.LootEntryData>> lootTableData = new HashMap<>();

        server.reloadableRegistries().get().registryOrThrow(Registries.LOOT_TABLE)
            .holders()
            .forEach(holder -> {
                try {
                    LootTable table = holder.value();
                    ResourceLocation id = holder.key().location();
                    boolean isChest = table.getParamSet() == LootContextParamSets.CHEST;
                    boolean isNonBossEntity = table.getParamSet() == LootContextParamSets.ENTITY
                        && !id.getPath().equals("entities/ender_dragon")
                        && !id.getPath().equals("entities/wither");
                    if (isChest || isNonBossEntity) {
                        List<LootTableSyncPayload.LootEntryData> entries = analyzeLootTable(table);
                        if (!entries.isEmpty()) {
                            lootTableData.put(id, entries);
                        }
                    }
                } catch (Exception ignored) {
                }
            });

        PacketDistributor.sendToPlayer(player, new LootTableSyncPayload(lootTableData));
    }

    private static List<LootTableSyncPayload.LootEntryData> analyzeLootTable(LootTable table) {
        Map<Item, ItemChanceAccumulator> itemAccumulators = new HashMap<>();

        List<LootPool> pools = ((LootTableAccessor) table).getPools();
        for (LootPool pool : pools) {
            analyzePool(pool, itemAccumulators);
        }

        List<LootTableSyncPayload.LootEntryData> entries = new ArrayList<>();
        for (Map.Entry<Item, ItemChanceAccumulator> entry : itemAccumulators.entrySet()) {
            ItemChanceAccumulator acc = entry.getValue();
            entries.add(new LootTableSyncPayload.LootEntryData(entry.getKey(), acc.maxChance, !acc.hasUnconditional));
        }

        entries.sort((a, b) -> Float.compare(b.chance(), a.chance()));
        return entries;
    }

    private static void analyzePool(LootPool pool, Map<Item, ItemChanceAccumulator> itemAccumulators) {
        LootPoolAccessor poolAccessor = (LootPoolAccessor) pool;
        List<LootPoolEntryContainer> entries = poolAccessor.getEntries();
        boolean poolConditional = hasNonTrivialCondition(poolAccessor.getConditions());

        List<ItemWithWeight> itemsWithWeight = new ArrayList<>();
        int totalWeight = 0;

        for (LootPoolEntryContainer entry : entries) {
            totalWeight += collectLootItems(entry, poolConditional, itemsWithWeight);
        }

        if (totalWeight > 0) {
            for (ItemWithWeight item : itemsWithWeight) {
                float chance = (float) item.weight / totalWeight;
                ItemChanceAccumulator acc = itemAccumulators.computeIfAbsent(item.item, k -> new ItemChanceAccumulator());
                acc.maxChance = Math.max(acc.maxChance, chance);
                if (!item.conditional) {
                    acc.hasUnconditional = true;
                }
            }
        }
    }

    private static int collectLootItems(
        LootPoolEntryContainer entry,
        boolean inheritedConditional,
        List<ItemWithWeight> output
    ) {
        List<LootItemCondition> entryConditions = ((LootPoolEntryContainerAccessor) entry).getConditions();
        boolean isConditional = inheritedConditional || hasNonTrivialCondition(entryConditions);

        if (entry instanceof LootItem lootItem) {
            Holder<Item> itemHolder = ((LootItemAccessor) lootItem).getItem();
            int weight = ((LootPoolSingletonContainerAccessor) lootItem).getWeight();
            if (weight <= 0) weight = 1;
            output.add(new ItemWithWeight(itemHolder.value(), weight, isConditional));
            return weight;
        }

        if (entry instanceof CompositeEntryBase composite) {
            int subTotal = 0;
            for (LootPoolEntryContainer child : ((CompositeEntryBaseAccessor) composite).getChildren()) {
                subTotal += collectLootItems(child, isConditional, output);
            }
            return subTotal;
        }

        return 0;
    }

    private static boolean hasNonTrivialCondition(List<LootItemCondition> conditions) {
        if (conditions == null || conditions.isEmpty()) {
            return false;
        }
        for (LootItemCondition condition : conditions) {
            if (!isTrivialCondition(condition)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isTrivialCondition(LootItemCondition condition) {
        LootItemConditionType type = condition.getType();
        if (type == LootItemConditions.KILLED_BY_PLAYER
                || type == LootItemConditions.RANDOM_CHANCE
                || type == LootItemConditions.RANDOM_CHANCE_WITH_ENCHANTED_BONUS
                || type == LootItemConditions.SURVIVES_EXPLOSION) {
            return true;
        }
        if (condition instanceof InvertedLootItemCondition inverted) {
            return inverted.term().getType() == LootItemConditions.KILLED_BY_PLAYER;
        }
        return false;
    }

    private static final class ItemChanceAccumulator {
        float maxChance = 0.0F;
        boolean hasUnconditional = false;
    }

    private record ItemWithWeight(Item item, int weight, boolean conditional) {}
}
