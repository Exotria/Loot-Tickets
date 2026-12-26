package com.leclowndu93150.loottickets.command;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.component.LootTicketData;
import com.leclowndu93150.loottickets.item.SpawnerTicketItem;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import com.leclowndu93150.loottickets.registry.ModItems;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Collection;

@EventBusSubscriber(modid = LootTickets.MODID)
public class LootTicketsCommand {

    private static final SuggestionProvider<CommandSourceStack> CHEST_LOOT_TABLE_SUGGESTIONS = (context, builder) -> {
        var registry = context.getSource().getServer().reloadableRegistries().get().registryOrThrow(Registries.LOOT_TABLE);
        return SharedSuggestionProvider.suggestResource(
            registry.holders()
                .filter(holder -> holder.value().getParamSet() == LootContextParamSets.CHEST)
                .map(holder -> holder.key().location()),
            builder
        );
    };

    private static final SuggestionProvider<CommandSourceStack> ALL_LOOT_TABLE_SUGGESTIONS = (context, builder) -> {
        var registry = context.getSource().getServer().reloadableRegistries().get().registryOrThrow(Registries.LOOT_TABLE);
        return SharedSuggestionProvider.suggestResource(
            registry.holders().map(holder -> holder.key().location()),
            builder
        );
    };

    private static final SuggestionProvider<CommandSourceStack> ENTITY_TYPE_SUGGESTIONS = (context, builder) ->
        SharedSuggestionProvider.suggestResource(BuiltInRegistries.ENTITY_TYPE.keySet(), builder);

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        dispatcher.register(Commands.literal("loottickets")
            .requires(source -> source.hasPermission(2))
            .then(Commands.literal("give")
                .then(Commands.argument("targets", EntityArgument.players())
                    .then(Commands.argument("loot_table", ResourceLocationArgument.id())
                        .suggests(CHEST_LOOT_TABLE_SUGGESTIONS)
                        .executes(context -> giveTicket(context, 1))
                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 64))
                            .executes(context -> giveTicket(context, IntegerArgumentType.getInteger(context, "count")))
                        )
                    )
                )
            )
            .then(Commands.literal("give_spawner")
                .then(Commands.argument("targets", EntityArgument.players())
                    .then(Commands.argument("entity_type", ResourceLocationArgument.id())
                        .suggests(ENTITY_TYPE_SUGGESTIONS)
                        .executes(context -> giveSpawnerTicket(context, 1))
                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 64))
                            .executes(context -> giveSpawnerTicket(context, IntegerArgumentType.getInteger(context, "count")))
                        )
                    )
                )
            )
            .then(Commands.literal("list")
                .executes(LootTicketsCommand::listLootTables)
            )
            .then(Commands.literal("catalog")
                .then(Commands.literal("unlock_all")
                    .then(Commands.argument("targets", EntityArgument.players())
                        .executes(LootTicketsCommand::catalogUnlockAll)
                    )
                )
                .then(Commands.literal("complete_dimension")
                    .then(Commands.argument("targets", EntityArgument.players())
                        .then(Commands.argument("dimension", ResourceLocationArgument.id())
                            .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(
                                com.leclowndu93150.loottickets.catalog.DimensionCatalogRegistry.getDimensionCatalogs()
                                    .stream().map(com.leclowndu93150.loottickets.catalog.DimensionCatalogRegistry.DimensionCatalog::dimensionId),
                                builder
                            ))
                            .executes(LootTicketsCommand::catalogCompleteDimension)
                        )
                    )
                )
                .then(Commands.literal("reset")
                    .then(Commands.argument("targets", EntityArgument.players())
                        .executes(LootTicketsCommand::catalogReset)
                    )
                )
                .then(Commands.literal("status")
                    .then(Commands.argument("target", EntityArgument.player())
                        .executes(LootTicketsCommand::catalogStatus)
                    )
                )
            )
            .then(Commands.literal("maximize")
                .then(Commands.argument("targets", EntityArgument.players())
                    .executes(LootTicketsCommand::maximizeTargets)
                )
            )
        );
    }

    private static int maximizeTargets(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(context, "targets");
        for (ServerPlayer player : targets) {
            com.leclowndu93150.loottickets.item.CreativeMaximizerItem.maximizePlayer(player);
        }
        context.getSource().sendSuccess(() -> Component.literal(
            "Maximized Ticket Wand & Chilled Sunglasses for " + targets.size() + " player(s)."
        ), true);
        return targets.size();
    }

    private static int catalogUnlockAll(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(context, "targets");
        var dims = com.leclowndu93150.loottickets.catalog.DimensionCatalogRegistry.getDimensionCatalogs();
        int totalEntries = 0;

        for (ServerPlayer player : targets) {
            var data = player.getData(com.leclowndu93150.loottickets.registry.ModAttachments.PLAYER_CATALOG);
            java.util.Map<com.leclowndu93150.loottickets.catalog.CatalogKey, Integer> additions = new java.util.LinkedHashMap<>();
            for (var dim : dims) {
                for (var key : dim.entries()) {
                    int needed = Math.max(0, key.getBlueprintThreshold() - data.getTurnInCount(key));
                    if (needed > 0) {
                        additions.put(key, needed);
                    }
                    totalEntries++;
                }
            }
            var updated = data.withAddedTurnIns(additions);
            player.setData(com.leclowndu93150.loottickets.registry.ModAttachments.PLAYER_CATALOG, updated);
            com.leclowndu93150.loottickets.network.ModNetworking.sendCatalogToPlayer(player);
        }

        int finalCount = targets.size();
        int entryCount = dims.stream().mapToInt(d -> d.entries().size()).sum();
        context.getSource().sendSuccess(() -> Component.literal(
            "Unlocked all " + entryCount + " catalog entries & blueprints for " + finalCount + " player(s)."
        ), true);
        return finalCount;
    }

    private static int catalogCompleteDimension(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(context, "targets");
        ResourceLocation dimId = ResourceLocationArgument.getId(context, "dimension");
        var dim = com.leclowndu93150.loottickets.catalog.DimensionCatalogRegistry.getCatalog(dimId);
        if (dim == null) {
            context.getSource().sendFailure(Component.literal("Unknown catalog dimension: " + dimId));
            return 0;
        }
        for (ServerPlayer player : targets) {
            var data = player.getData(com.leclowndu93150.loottickets.registry.ModAttachments.PLAYER_CATALOG);
            java.util.Map<com.leclowndu93150.loottickets.catalog.CatalogKey, Integer> additions = new java.util.LinkedHashMap<>();
            for (var key : dim.entries()) {
                if (!data.isDiscovered(key)) {
                    additions.put(key, 1);
                }
            }
            var updated = data.withAddedTurnIns(additions);
            player.setData(com.leclowndu93150.loottickets.registry.ModAttachments.PLAYER_CATALOG, updated);
            com.leclowndu93150.loottickets.network.ModNetworking.sendCatalogToPlayer(player);
        }
        context.getSource().sendSuccess(() -> Component.literal(
            "Completed " + dimId + " (" + dim.entries().size() + " entries) for " + targets.size() + " player(s)."
        ), true);
        return targets.size();
    }

    private static int catalogReset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(context, "targets");
        for (ServerPlayer player : targets) {
            player.setData(
                com.leclowndu93150.loottickets.registry.ModAttachments.PLAYER_CATALOG,
                com.leclowndu93150.loottickets.catalog.PlayerCatalogData.EMPTY
            );
            com.leclowndu93150.loottickets.network.ModNetworking.sendCatalogToPlayer(player);
        }
        context.getSource().sendSuccess(() -> Component.literal(
            "Reset Ticket Catalog progress for " + targets.size() + " player(s)."
        ), true);
        return targets.size();
    }

    private static int catalogStatus(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(context, "target");
        var data = target.getData(com.leclowndu93150.loottickets.registry.ModAttachments.PLAYER_CATALOG);
        int blueprints = data.getUnlockedBlueprints(
            com.leclowndu93150.loottickets.Config.catalogChestBlueprintCost,
            com.leclowndu93150.loottickets.Config.catalogMobBlueprintCost,
            com.leclowndu93150.loottickets.Config.catalogSpawnerBlueprintCost
        ).size();
        context.getSource().sendSuccess(() -> Component.literal(
            target.getScoreboardName() + ": " + data.totalDiscoveries() + " discovered, "
                + blueprints + " blueprints unlocked, "
                + data.claimedDimensions().size() + " trophies claimed."
        ), false);
        return 1;
    }

    private static int giveTicket(CommandContext<CommandSourceStack> context, int count) throws CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(context, "targets");
        ResourceLocation lootTableLocation = ResourceLocationArgument.getId(context, "loot_table");
        ResourceKey<LootTable> lootTableKey = ResourceKey.create(Registries.LOOT_TABLE, lootTableLocation);

        for (ServerPlayer player : targets) {
            ItemStack ticket = new ItemStack(ModItems.LOOT_TICKET.get(), count);
            ticket.set(ModDataComponents.LOOT_TICKET_DATA.get(), new LootTicketData(lootTableKey));

            if (!player.getInventory().add(ticket)) {
                player.drop(ticket, false);
            }
        }

        if (targets.size() == 1) {
            context.getSource().sendSuccess(() -> Component.translatable(
                "commands.loottickets.give.success.single",
                count,
                lootTableKey.location().toString(),
                targets.iterator().next().getDisplayName()
            ), true);
        } else {
            context.getSource().sendSuccess(() -> Component.translatable(
                "commands.loottickets.give.success.multiple",
                count,
                lootTableKey.location().toString(),
                targets.size()
            ), true);
        }

        return targets.size();
    }

    private static int giveSpawnerTicket(CommandContext<CommandSourceStack> context, int count) throws CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(context, "targets");
        ResourceLocation entityId = ResourceLocationArgument.getId(context, "entity_type");

        for (ServerPlayer player : targets) {
            ItemStack ticket = SpawnerTicketItem.createTicket(ModItems.SPAWNER_TICKET.get(), entityId, count);

            if (!player.getInventory().add(ticket)) {
                player.drop(ticket, false);
            }
        }

        if (targets.size() == 1) {
            context.getSource().sendSuccess(() -> Component.translatable(
                "commands.loottickets.give_spawner.success.single",
                count,
                entityId.toString(),
                targets.iterator().next().getDisplayName()
            ), true);
        } else {
            context.getSource().sendSuccess(() -> Component.translatable(
                "commands.loottickets.give_spawner.success.multiple",
                count,
                entityId.toString(),
                targets.size()
            ), true);
        }

        return targets.size();
    }

    private static int listLootTables(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();

        source.sendSuccess(() -> Component.literal("=== All Loot Tables ==="), false);

        var tables = source.getServer().reloadableRegistries().get().registryOrThrow(Registries.LOOT_TABLE)
            .holders()
            .map(holder -> holder.key().location().toString())
            .sorted()
            .toList();

        for (String table : tables) {
            source.sendSuccess(() -> Component.literal("  - " + table), false);
        }

        source.sendSuccess(() -> Component.literal("Total: " + tables.size() + " loot tables"), false);
        source.sendSuccess(() -> Component.literal("Use: /loottickets give @p <loot_table>"), false);

        return 1;
    }
}
