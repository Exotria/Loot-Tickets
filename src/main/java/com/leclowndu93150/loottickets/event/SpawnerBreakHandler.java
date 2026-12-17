package com.leclowndu93150.loottickets.event;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.item.SpawnerTicketItem;
import com.leclowndu93150.loottickets.registry.ModItems;
import com.leclowndu93150.loottickets.util.LootTableStructureResolver;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = LootTickets.MODID)
public class SpawnerBreakHandler {

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!Config.enableSpawnerTickets) {
            return;
        }

        if (!(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }

        Player player = event.getPlayer();
        if (player == null || player.isCreative() || player instanceof FakePlayer) {
            return;
        }

        BlockPos pos = event.getPos();
        BlockEntity blockEntity = serverLevel.getBlockEntity(pos);
        if (!(blockEntity instanceof SpawnerBlockEntity spawnerBE)) {
            return;
        }

        ResourceLocation entityId = extractSpawnerEntityId(spawnerBE);
        if (entityId == null) {
            return;
        }

        LootTableStructureResolver.recordObservedStructureSpawner(serverLevel, pos, entityId);

        if (!player.hasCorrectToolForDrops(event.getState(), serverLevel, pos)) {
            return;
        }

        if (hasSilkTouch(player.getMainHandItem(), serverLevel)) {
            return;
        }

        ItemStack ticket = SpawnerTicketItem.createTicket(ModItems.SPAWNER_TICKET.get(), entityId);
        Block.popResource(serverLevel, pos, ticket);

        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.5;
        double cz = pos.getZ() + 0.5;
        serverLevel.sendParticles(ParticleTypes.FLAME, cx, cy, cz, 12, 0.35, 0.35, 0.35, 0.04);
        serverLevel.sendParticles(ParticleTypes.ENCHANT, cx, cy + 0.2, cz, 20, 0.4, 0.4, 0.4, 0.4);
    }

    private static boolean hasSilkTouch(ItemStack tool, ServerLevel level) {
        if (tool.isEmpty()) {
            return false;
        }
        return level.registryAccess()
            .lookup(Registries.ENCHANTMENT)
            .flatMap(registry -> registry.get(Enchantments.SILK_TOUCH))
            .map(holder -> tool.getEnchantmentLevel(holder) > 0)
            .orElse(false);
    }

    @Nullable
    private static ResourceLocation extractSpawnerEntityId(SpawnerBlockEntity spawnerBE) {
        CompoundTag spawnerTag = spawnerBE.getSpawner().save(new CompoundTag());

        if (spawnerTag.contains("SpawnData", Tag.TAG_COMPOUND)) {
            CompoundTag spawnData = spawnerTag.getCompound("SpawnData");
            if (spawnData.contains("entity", Tag.TAG_COMPOUND)) {
                CompoundTag entityTag = spawnData.getCompound("entity");
                if (entityTag.contains("id", Tag.TAG_STRING)) {
                    ResourceLocation parsed = ResourceLocation.tryParse(entityTag.getString("id"));
                    if (parsed != null) {
                        return parsed;
                    }
                }
            }
        }

        if (spawnerTag.contains("SpawnPotentials", Tag.TAG_LIST)) {
            ListTag potentials = spawnerTag.getList("SpawnPotentials", Tag.TAG_COMPOUND);
            for (int i = 0; i < potentials.size(); i++) {
                CompoundTag entry = potentials.getCompound(i);
                if (entry.contains("data", Tag.TAG_COMPOUND)) {
                    CompoundTag data = entry.getCompound("data");
                    if (data.contains("entity", Tag.TAG_COMPOUND)) {
                        CompoundTag entityTag = data.getCompound("entity");
                        if (entityTag.contains("id", Tag.TAG_STRING)) {
                            ResourceLocation parsed = ResourceLocation.tryParse(entityTag.getString("id"));
                            if (parsed != null) {
                                return parsed;
                            }
                        }
                    }
                }
            }
        }

        return null;
    }
}
