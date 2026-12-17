package com.leclowndu93150.loottickets.item;

import com.leclowndu93150.loottickets.event.TicketPickupHandler;
import com.leclowndu93150.loottickets.registry.ModItems;
import com.leclowndu93150.loottickets.util.LootTableStructureResolver;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootTable;
import org.joml.Vector3f;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A Compass coated in Glimmering Gelatin.
 * - Right-click: Identifies which structure(s) you are currently inside and reports available loot tables.
 * - Shift-right-click: Consumes the compass to transform it into a random Loot Ticket from
 *   the combined loot table pool of all structure(s) you are currently standing inside.
 */
public class GlimmeringCompassItem extends Item {

    private static final DustParticleOptions GELATIN_SPARK =
        new DustParticleOptions(new Vector3f(0.86F, 0.38F, 0.96F), 0.9F);
    private static final DustParticleOptions GOLD_SPARK =
        new DustParticleOptions(new Vector3f(1.0F, 0.84F, 0.36F), 0.75F);

    public GlimmeringCompassItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        return handleUse(context.getLevel(), player, context.getHand()).getResult();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand usedHand) {
        return handleUse(level, player, usedHand);
    }

    private InteractionResultHolder<ItemStack> handleUse(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide || !(level instanceof ServerLevel serverLevel)) {
            return InteractionResultHolder.sidedSuccess(stack, true);
        }

        List<ResourceLocation> structures = LootTableStructureResolver.getStructuresAt(serverLevel, player.blockPosition());
        if (structures.isEmpty()) {
            player.displayClientMessage(
                Component.translatable("message.loottickets.glimmering_compass.no_structure")
                    .withStyle(ChatFormatting.GRAY),
                false
            );
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_CLUSTER_HIT, SoundSource.PLAYERS, 0.45F, 0.75F);
            return InteractionResultHolder.success(stack);
        }

        Set<String> prettyNames = new LinkedHashSet<>();
        for (ResourceLocation structureId : structures) {
            prettyNames.add(LootTableStructureResolver.formatStructureName(structureId));
        }
        String joinedNames = String.join(", ", prettyNames);

        List<ResourceKey<LootTable>> tables = LootTableStructureResolver.getChestLootTablesForStructures(serverLevel, structures);
        List<ResourceLocation> spawners = LootTableStructureResolver.getSpawnerEntitiesForStructures(serverLevel, structures);
        int totalPool = tables.size() + spawners.size();
        if (totalPool == 0) {
            player.displayClientMessage(
                Component.translatable("message.loottickets.glimmering_compass.no_loot", joinedNames)
                    .withStyle(ChatFormatting.YELLOW),
                false
            );
            level.playSound(null, player.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.5F, 1.1F);
            return InteractionResultHolder.success(stack);
        }

        if (!player.isShiftKeyDown()) {
            Component detectedMsg = buildDetectedMessage(joinedNames, tables.size(), spawners.size());
            String promptKey;
            if (!tables.isEmpty() && !spawners.isEmpty()) {
                promptKey = "message.loottickets.glimmering_compass.prompt_both";
            } else if (!spawners.isEmpty()) {
                promptKey = "message.loottickets.glimmering_compass.prompt_spawner";
            } else {
                promptKey = "message.loottickets.glimmering_compass.prompt";
            }
            player.displayClientMessage(detectedMsg.copy().withStyle(ChatFormatting.AQUA), false);
            player.displayClientMessage(
                Component.translatable(promptKey).withStyle(ChatFormatting.LIGHT_PURPLE),
                false
            );
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.75F, 1.25F);
            spawnSparkles(serverLevel, player, 8);
            return InteractionResultHolder.success(stack);
        }

        // Shift-right-click: consume the compass for a random Loot or Spawner Ticket from the current structure(s)!
        int pick = serverLevel.random.nextInt(totalPool);
        ItemStack ticket;
        Component imprintedMsg;
        if (pick < tables.size()) {
            ResourceKey<LootTable> chosen = tables.get(pick);
            ticket = LootTicketItem.createTicket(ModItems.LOOT_TICKET.get(), chosen);
            String ticketName = LootTicketItem.formatLootTablePath(chosen.location());
            imprintedMsg = Component.translatable("message.loottickets.glimmering_compass.imprinted", ticketName, joinedNames);
        } else {
            ResourceLocation chosenSpawner = spawners.get(pick - tables.size());
            ticket = SpawnerTicketItem.createTicket(ModItems.SPAWNER_TICKET.get(), chosenSpawner);
            Component spawnerName = SpawnerTicketItem.getEntityDisplayName(chosenSpawner);
            imprintedMsg = Component.translatable("message.loottickets.glimmering_compass.imprinted_spawner", spawnerName, joinedNames);
        }

        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }

        TicketPickupHandler.giveTicketToPlayer(player, ticket);

        player.displayClientMessage(imprintedMsg.copy().withStyle(ChatFormatting.GREEN), false);

        level.playSound(null, player.blockPosition(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 0.75F, 1.25F);
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 1.4F);
        level.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.65F, 1.15F);
        spawnSparkles(serverLevel, player, 18);

        return InteractionResultHolder.success(player.getItemInHand(hand));
    }

    private static Component buildDetectedMessage(String joinedNames, int tableCount, int spawnerCount) {
        if (spawnerCount == 0) {
            String key = tableCount == 1
                ? "message.loottickets.glimmering_compass.detected_single"
                : "message.loottickets.glimmering_compass.detected_multiple";
            return Component.translatable(key, joinedNames, tableCount);
        }
        if (tableCount == 0) {
            String key = spawnerCount == 1
                ? "message.loottickets.glimmering_compass.detected_spawner_single"
                : "message.loottickets.glimmering_compass.detected_spawner_multiple";
            return Component.translatable(key, joinedNames, spawnerCount);
        }
        Component tablePart = Component.translatable(
            tableCount == 1
                ? "message.loottickets.glimmering_compass.part_table_single"
                : "message.loottickets.glimmering_compass.part_table_multiple",
            tableCount
        );
        Component spawnerPart = Component.translatable(
            spawnerCount == 1
                ? "message.loottickets.glimmering_compass.part_spawner_single"
                : "message.loottickets.glimmering_compass.part_spawner_multiple",
            spawnerCount
        );
        return Component.translatable("message.loottickets.glimmering_compass.detected_both", joinedNames, tablePart, spawnerPart);
    }

    private static void spawnSparkles(ServerLevel level, Player player, int count) {
        double cx = player.getX();
        double cy = player.getY() + 1.05;
        double cz = player.getZ();
        level.sendParticles(GELATIN_SPARK, cx, cy, cz, count, 0.45, 0.35, 0.45, 0.03);
        level.sendParticles(GOLD_SPARK, cx, cy, cz, count / 2, 0.35, 0.3, 0.35, 0.02);
        level.sendParticles(ParticleTypes.ENCHANT, cx, cy + 0.2, cz, count, 0.4, 0.35, 0.4, 0.3);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("item.loottickets.glimmering_compass.flavor")
            .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        tooltipComponents.add(Component.translatable("item.loottickets.glimmering_compass.tooltip_scan")
            .withStyle(ChatFormatting.AQUA));
        tooltipComponents.add(Component.translatable("item.loottickets.glimmering_compass.tooltip_imprint")
            .withStyle(ChatFormatting.LIGHT_PURPLE));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
