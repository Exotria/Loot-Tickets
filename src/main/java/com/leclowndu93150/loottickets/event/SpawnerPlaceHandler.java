package com.leclowndu93150.loottickets.event;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.component.SpawnerTicketData;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.Optional;

@EventBusSubscriber(modid = LootTickets.MODID)
public class SpawnerPlaceHandler {

    /**
     * Vanilla SpawnerBlockEntity#onlyOpCanSetNbt returns true, which strips BLOCK_ENTITY_DATA
     * when placed by non-OP Survival players. This handler applies our SPAWNER_TICKET_DATA
     * component directly to the placed spawner so prize-earned spawners work for all players.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.isCanceled()) {
            return;
        }

        if (!(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }

        BlockState placedState = event.getPlacedBlock();
        if (!placedState.is(Blocks.SPAWNER)) {
            return;
        }

        if (!(event.getEntity() instanceof Player player)) {
            return;
        }

        SpawnerTicketData data = findSpawnerData(player.getMainHandItem());
        if (data == null) {
            data = findSpawnerData(player.getOffhandItem());
        }
        if (data == null) {
            return;
        }

        BlockPos pos = event.getPos();
        BlockEntity blockEntity = serverLevel.getBlockEntity(pos);
        if (!(blockEntity instanceof SpawnerBlockEntity spawnerBE)) {
            return;
        }

        Optional<EntityType<?>> entityType = BuiltInRegistries.ENTITY_TYPE.getOptional(data.entityType());
        if (entityType.isEmpty()) {
            return;
        }

        spawnerBE.setEntityId(entityType.get(), serverLevel.getRandom());
        spawnerBE.setChanged();
        serverLevel.sendBlockUpdated(pos, placedState, placedState, Block.UPDATE_ALL);
    }

    private static SpawnerTicketData findSpawnerData(ItemStack stack) {
        if (stack.is(Items.SPAWNER)) {
            return stack.get(ModDataComponents.SPAWNER_TICKET_DATA.get());
        }
        return null;
    }
}
