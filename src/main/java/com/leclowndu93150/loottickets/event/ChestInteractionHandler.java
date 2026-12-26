package com.leclowndu93150.loottickets.event;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.compat.lootr.LootrCompat;
import com.leclowndu93150.loottickets.component.LootTicketData;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import com.leclowndu93150.loottickets.registry.ModEnchantments;
import com.leclowndu93150.loottickets.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecartContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TrappedChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = LootTickets.MODID)
public class ChestInteractionHandler {

    private static final String LOOTR_MODID = "lootr";

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        ItemStack heldItem = event.getItemStack();
        Level level = event.getLevel();

        boolean isWand = heldItem.is(ModItems.TICKET_EXTRACTOR.get());
        boolean isEnchantedTool = !isWand && ModEnchantments.hasTicketExtraction(heldItem, level);

        if (!isWand && !isEnchantedTool) {
            return;
        }

        if (player instanceof FakePlayer) {
            return;
        }

        com.leclowndu93150.loottickets.component.WandUpgrades wandUpgrades = isWand
            ? com.leclowndu93150.loottickets.item.TicketExtractorItem.getUpgrades(heldItem)
            : com.leclowndu93150.loottickets.component.WandUpgrades.EMPTY;

        BlockPos pos = event.getPos();
        BlockEntity blockEntity = level.getBlockEntity(pos);

        // Right-clicking a Frienderman Courier Box with the Ticket Wand summons Frienderman immediately
        if (isWand && !player.isShiftKeyDown()
                && blockEntity instanceof com.leclowndu93150.loottickets.block.FriendermanBoxBlockEntity friendermanBox) {
            if (!friendermanBox.isDispatching()) {
                if (!level.isClientSide && level instanceof ServerLevel serverLevel
                        && player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                    friendermanBox.setDispatching(true);
                    com.leclowndu93150.loottickets.entity.FriendermanEntity.summonForBox(serverLevel, pos, serverPlayer);
                }
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
                return;
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.CONSUME);
            return;
        }

        // Brush Power: skip archaeology brushing on vanilla Suspicious Sand & Suspicious Gravel
        if (isWand && !player.isShiftKeyDown()
                && wandUpgrades.brushPower() && wandUpgrades.brushEnabled()
                && blockEntity instanceof net.minecraft.world.level.block.entity.BrushableBlockEntity brushable) {
            ResourceKey<LootTable> archTable = ((com.leclowndu93150.loottickets.mixin.BrushableBlockEntityAccessor) brushable).getLootTable();
            if (archTable != null) {
                if (!Config.isLootTableRedeemable(archTable.location())) {
                    if (!level.isClientSide) {
                        player.displayClientMessage(Component.translatable("message.loottickets.blacklisted"), true);
                        level.playSound(null, pos, SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 1.0F, 1.0F);
                    }
                    event.setCanceled(true);
                    event.setCancellationResult(InteractionResult.FAIL);
                    return;
                }
                if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
                    ItemStack ticket = new ItemStack(ModItems.LOOT_TICKET.get());
                    ticket.set(ModDataComponents.LOOT_TICKET_DATA.get(), new LootTicketData(archTable));
                    TicketPickupHandler.giveTicketToPlayer(player, ticket);

                    BlockState current = level.getBlockState(pos);
                    BlockState turnsInto = (current.getBlock() instanceof net.minecraft.world.level.block.BrushableBlock bb)
                        ? bb.getTurnsInto().defaultBlockState()
                        : net.minecraft.world.level.block.Blocks.SAND.defaultBlockState();
                    level.setBlock(pos, turnsInto, net.minecraft.world.level.block.Block.UPDATE_ALL);

                    spawnMagicalParticles(serverLevel, pos);
                    level.playSound(null, pos, SoundEvents.BRUSH_SAND_COMPLETED, SoundSource.BLOCKS, 0.9F, 1.15F);
                }
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
                return;
            }
        }

        if (isWand && !wandUpgrades.chestExtractionEnabled()) {
            return;
        }

        if (ModList.get().isLoaded(LOOTR_MODID)) {
            if (handleLootrInteraction(blockEntity, player, level, pos, event, isEnchantedTool)) {
                return;
            }
        }

        if (!(blockEntity instanceof RandomizableContainer container)) {
            return;
        }

        ResourceKey<LootTable> lootTable = container.getLootTable();

        if (lootTable != null) {
            // Check if loot table is blacklisted
            if (!Config.isLootTableRedeemable(lootTable.location())) {
                if (!level.isClientSide) {
                    player.displayClientMessage(Component.translatable("message.loottickets.blacklisted"), true);
                    level.playSound(null, pos, SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 1.0F, 1.0F);
                }
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.FAIL);
                return;
            }

            if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
                com.leclowndu93150.loottickets.util.LootTableStructureResolver.recordObservedStructureTable(
                    serverLevel, pos, lootTable.location()
                );

                ItemStack ticket = new ItemStack(ModItems.LOOT_TICKET.get());
                ticket.set(ModDataComponents.LOOT_TICKET_DATA.get(), new LootTicketData(lootTable));

                TicketPickupHandler.giveTicketToPlayer(player, ticket);

                container.setLootTable(null);
                blockEntity.setChanged();

                triggerTrapIfNeeded(level, pos, blockEntity, player);

                spawnMagicalParticles(serverLevel, pos);

                level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP,
                    SoundSource.PLAYERS, 1.0F, 1.2F);
            }

            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        } else if (isWand && wandUpgrades.activeMode() == com.leclowndu93150.loottickets.component.WandUpgrades.WandMode.NONE) {
            if (!level.isClientSide) {
                level.playSound(null, pos, SoundEvents.VILLAGER_NO,
                    SoundSource.PLAYERS, 1.0F, 1.0F);
            }

            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    private static boolean handleLootrInteraction(BlockEntity blockEntity, Player player, Level level, BlockPos pos, PlayerInteractEvent.RightClickBlock event, boolean isEnchantedTool) {
        if (blockEntity != null && LootrCompat.isLootrBlockEntity(blockEntity)) {
            boolean handled = LootrCompat.handleLootrExtraction(blockEntity, player, level, pos, isEnchantedTool);
            if (handled) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
            return true;
        }
        return false;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        ItemStack heldItem = event.getItemStack();
        Level level = event.getLevel();

        boolean isWand = heldItem.is(ModItems.TICKET_EXTRACTOR.get());
        boolean isEnchantedTool = !isWand && ModEnchantments.hasTicketExtraction(heldItem, level);

        if (!isWand && !isEnchantedTool) {
            return;
        }

        if (player instanceof FakePlayer) {
            return;
        }

        Entity target = event.getTarget();
        if (!(target instanceof AbstractMinecartContainer minecart)) {
            return;
        }

        ResourceKey<LootTable> lootTable = minecart.getLootTable();

        if (lootTable != null) {
            // Check if loot table is blacklisted
            if (!Config.isLootTableRedeemable(lootTable.location())) {
                if (!level.isClientSide) {
                    player.displayClientMessage(Component.translatable("message.loottickets.blacklisted"), true);
                    level.playSound(null, target.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 1.0F, 1.0F);
                }
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.FAIL);
                return;
            }

            if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
                ItemStack ticket = new ItemStack(ModItems.LOOT_TICKET.get());
                ticket.set(ModDataComponents.LOOT_TICKET_DATA.get(), new LootTicketData(lootTable));

                TicketPickupHandler.giveTicketToPlayer(player, ticket);

                minecart.setLootTable(null);

                spawnMagicalParticles(serverLevel, target.blockPosition());

                level.playSound(null, target.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP,
                    SoundSource.PLAYERS, 1.0F, 1.2F);
            }

            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        } else if (isWand) {
            if (!level.isClientSide) {
                level.playSound(null, target.blockPosition(), SoundEvents.VILLAGER_NO,
                    SoundSource.PLAYERS, 1.0F, 1.0F);
            }

            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    private static void spawnMagicalParticles(ServerLevel level, BlockPos pos) {
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.7;
        double cz = pos.getZ() + 0.5;
        level.sendParticles(ParticleTypes.ENCHANT, cx, cy + 0.5, cz, 30, 0.4, 0.3, 0.4, 0.5);
        level.sendParticles(ParticleTypes.PORTAL, cx, cy, cz, 15, 0.3, 0.2, 0.3, 0.3);
        level.sendParticles(ParticleTypes.END_ROD, cx, cy, cz, 8, 0.3, 0.3, 0.3, 0.02);
    }

    private static void triggerTrapIfNeeded(Level level, BlockPos pos, BlockEntity blockEntity, Player player) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof TrappedChestBlock && blockEntity instanceof ChestBlockEntity chestBE) {
            // Temporarily increase open count so getSignal() returns > 0
            chestBE.startOpen(player);
            chestBE.stopOpen(player);
        }
    }
}
