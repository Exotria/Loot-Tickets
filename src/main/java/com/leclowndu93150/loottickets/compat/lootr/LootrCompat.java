package com.leclowndu93150.loottickets.compat.lootr;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.component.LootTicketData;
import com.leclowndu93150.loottickets.event.TicketPickupHandler;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import com.leclowndu93150.loottickets.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.network.PacketDistributor;
import noobanidus.mods.lootr.common.block.LootrTrappedChestBlock;
import noobanidus.mods.lootr.common.block.entity.LootrChestBlockEntity;
import noobanidus.mods.lootr.common.api.LootrAPI;
import noobanidus.mods.lootr.common.api.data.ILootrInfoProvider;
import noobanidus.mods.lootr.common.api.data.blockentity.ILootrBlockEntity;
import noobanidus.mods.lootr.common.api.data.inventory.ILootrInventory;
import noobanidus.mods.lootr.neoforge.network.toClient.PacketOpenContainer;

public class LootrCompat {

    public static boolean isLootrBlockEntity(BlockEntity blockEntity) {
        return blockEntity instanceof ILootrBlockEntity;
    }

    public static boolean isUnopenedLootrFor(BlockEntity blockEntity, ServerPlayer player) {
        if (!(blockEntity instanceof ILootrBlockEntity lootrBE)) {
            return false;
        }
        return lootrBE.getInfoLootTable() != null && !lootrBE.hasServerOpened(player);
    }

    public static boolean handleLootrExtraction(BlockEntity blockEntity, Player player, Level level, BlockPos pos) {
        return handleLootrExtraction(blockEntity, player, level, pos, false);
    }

    public static boolean handleLootrExtraction(BlockEntity blockEntity, Player player, Level level, BlockPos pos, boolean allowNormalOpenWhenEmpty) {
        if (!(blockEntity instanceof ILootrBlockEntity lootrBE)) {
            return false;
        }

        ResourceKey<LootTable> lootTable = lootrBE.getInfoLootTable();

        if (lootTable == null) {
            if (allowNormalOpenWhenEmpty) {
                return false;
            }
            if (!level.isClientSide) {
                level.playSound(null, pos, SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 1.0F, 1.0F);
            }
            return true;
        }

        if (level.isClientSide) {
            if (allowNormalOpenWhenEmpty && lootrBE.hasClientOpened(player)) {
                return false;
            }
            return true;
        }

        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
            if (lootrBE.hasServerOpened(serverPlayer)) {
                if (allowNormalOpenWhenEmpty) {
                    return false;
                }
                level.playSound(null, pos, SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 1.0F, 1.0F);
                return true;
            }

            // Check if loot table is blacklisted
            if (!Config.isLootTableRedeemable(lootTable.location())) {
                player.displayClientMessage(Component.translatable("message.loottickets.blacklisted"), true);
                level.playSound(null, pos, SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 1.0F, 1.0F);
                return true;
            }

            ItemStack ticket = new ItemStack(ModItems.LOOT_TICKET.get());
            ticket.set(ModDataComponents.LOOT_TICKET_DATA.get(), new LootTicketData(lootTable));

            TicketPickupHandler.giveTicketToPlayer(player, ticket);

            if (lootrBE instanceof ILootrInfoProvider provider) {
                provider.addOpener(serverPlayer);
                provider.performUpdate(serverPlayer);
                ILootrInventory inventory = LootrAPI.getInventory(provider, serverPlayer);
                if (inventory != null) {
                    inventory.clearContent();
                }

                sendVisualUpdatePacket(serverPlayer, pos);
            }

            triggerTrapIfNeeded(level, pos, blockEntity, player);

            spawnMagicalParticles(serverLevel, pos);
            level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.0F, 1.2F);
        }

        return true;
    }

    private static void spawnMagicalParticles(ServerLevel level, BlockPos pos) {
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.7;
        double cz = pos.getZ() + 0.5;
        level.sendParticles(ParticleTypes.ENCHANT, cx, cy + 0.5, cz, 30, 0.4, 0.3, 0.4, 0.5);
        level.sendParticles(ParticleTypes.PORTAL, cx, cy, cz, 15, 0.3, 0.2, 0.3, 0.3);
        level.sendParticles(ParticleTypes.END_ROD, cx, cy, cz, 8, 0.3, 0.3, 0.3, 0.02);
    }

    private static void sendVisualUpdatePacket(ServerPlayer player, BlockPos pos) {
        PacketDistributor.sendToPlayer(player, new PacketOpenContainer(pos));
    }

    private static void triggerTrapIfNeeded(Level level, BlockPos pos, BlockEntity blockEntity, Player player) {
        if (level.getBlockState(pos).getBlock() instanceof LootrTrappedChestBlock
                && blockEntity instanceof LootrChestBlockEntity chestBE) {
            chestBE.startOpen(player);
            chestBE.stopOpen(player);
        }
    }
}
