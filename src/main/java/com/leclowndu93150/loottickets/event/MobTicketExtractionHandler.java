package com.leclowndu93150.loottickets.event;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.item.LootTicketItem;
import com.leclowndu93150.loottickets.registry.ModEnchantments;
import com.leclowndu93150.loottickets.registry.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.common.Tags;

/**
 * Handles the Mob Ticket Extraction weapon enchantment:
 * Non-boss mobs killed with a Mob Ticket Extraction weapon drop a Loot Ticket for their entity
 * loot table instead of their loot-table drops, while leaving equipped and picked-up gear intact.
 * Wardens are explicitly allowed (no boss healthbar).
 */
public class MobTicketExtractionHandler {

    public static boolean tryDropLootTicket(LivingEntity entity, DamageSource source) {
        if (!(entity.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        if (entity instanceof Player || entity instanceof ArmorStand) {
            return false;
        }
        if (isExcludedBoss(entity)) {
            return false;
        }

        ResourceLocation entityId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if (!Config.isEntityAllowedForMobExtraction(entityId)) {
            return false;
        }

        ItemStack weapon = resolveKillingWeapon(source);
        if (!ModEnchantments.hasMobTicketExtraction(weapon, serverLevel)) {
            return false;
        }

        ResourceKey<LootTable> lootTableKey = entity.getLootTable();
        if (lootTableKey == null || lootTableKey.equals(BuiltInLootTables.EMPTY)) {
            return false;
        }
        if (!Config.isLootTableRedeemable(lootTableKey.location())) {
            return false;
        }

        LootTable lootTable = serverLevel.getServer()
            .reloadableRegistries()
            .getLootTable(lootTableKey);
        if (lootTable == LootTable.EMPTY) {
            return false;
        }

        ItemStack ticket = LootTicketItem.createTicket(ModItems.LOOT_TICKET.get(), lootTableKey);
        entity.spawnAtLocation(ticket);
        return true;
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
