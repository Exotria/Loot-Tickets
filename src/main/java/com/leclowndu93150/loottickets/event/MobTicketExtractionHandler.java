package com.leclowndu93150.loottickets.event;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.item.LootTicketItem;
import com.leclowndu93150.loottickets.registry.ModEnchantments;
import com.leclowndu93150.loottickets.registry.ModItems;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/**
 * Handles the Mob Ticket Extraction weapon enchantment:
 * Non-boss mobs killed with a Mob Ticket Extraction weapon drop a Loot Ticket for their entity loot table
 * instead of their regular drops. Wardens are explicitly allowed (no boss healthbar).
 */
@EventBusSubscriber(modid = LootTickets.MODID)
public class MobTicketExtractionHandler {

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onLivingDrops(LivingDropsEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (entity instanceof Player || entity instanceof ArmorStand) {
            return;
        }
        if (isExcludedBoss(entity)) {
            return;
        }

        DamageSource source = event.getSource();
        ItemStack weapon = resolveKillingWeapon(source);
        if (!ModEnchantments.hasMobTicketExtraction(weapon, serverLevel)) {
            return;
        }

        ResourceKey<LootTable> lootTableKey = entity.getLootTable();
        if (lootTableKey == null || lootTableKey.equals(BuiltInLootTables.EMPTY)) {
            return;
        }
        if (!Config.isLootTableRedeemable(lootTableKey.location())) {
            return;
        }

        LootTable lootTable = serverLevel.getServer()
            .reloadableRegistries()
            .getLootTable(lootTableKey);
        if (lootTable == LootTable.EMPTY) {
            return;
        }

        ItemStack ticket = LootTicketItem.createTicket(ModItems.LOOT_TICKET.get(), lootTableKey);
        event.getDrops().clear();
        event.getDrops().add(new ItemEntity(
            serverLevel,
            entity.getX(),
            entity.getY() + 0.25,
            entity.getZ(),
            ticket
        ));
    }

    private static ItemStack resolveKillingWeapon(DamageSource source) {
        if (source == null) {
            return ItemStack.EMPTY;
        }
        ItemStack directWeapon = source.getWeaponItem();
        if (directWeapon != null && !directWeapon.isEmpty()) {
            return directWeapon;
        }
        if (source.getEntity() instanceof LivingEntity attacker) {
            return attacker.getMainHandItem();
        }
        return ItemStack.EMPTY;
    }

    private static boolean isExcludedBoss(LivingEntity entity) {
        // Warden has no boss healthbar and is explicitly eligible for Mob Ticket Extraction
        if (entity.getType() == EntityType.WARDEN) {
            return false;
        }
        return entity.getType().is(Tags.EntityTypes.BOSSES)
            || entity instanceof EnderDragon
            || entity instanceof WitherBoss;
    }
}
