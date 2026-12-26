package com.leclowndu93150.loottickets.event;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.compat.lootr.LootrCompat;
import com.leclowndu93150.loottickets.component.SunglassesUpgrades;
import com.leclowndu93150.loottickets.item.ChilledSunglassesItem;
import com.leclowndu93150.loottickets.network.SunglassesVisionSyncPayload;
import com.leclowndu93150.loottickets.util.LootTableStructureResolver;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Throttled (once per second) server-side scanner for Chilled Sunglasses Chest Vision and Structure Sight.
 * Strictly inspects ONLY already-loaded chunks ({@code getChunkNow}) — zero chunk loading and zero worldgen search.
 */
@EventBusSubscriber(modid = LootTickets.MODID)
public class SunglassesVisionServerHandler {

    private static final int MAX_CHESTS_PER_TYPE = 128;
    private static final int MAX_STRUCTURES = 48;
    private static final Set<UUID> ACTIVE_PLAYERS = Collections.newSetFromMap(new ConcurrentHashMap<>());

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if (level.getGameTime() % 20L != 0L) {
            return;
        }

        ItemStack glasses = ChilledSunglassesItem.getEquippedSunglasses(player);
        SunglassesUpgrades upgrades = glasses.isEmpty() ? SunglassesUpgrades.EMPTY : ChilledSunglassesItem.getUpgrades(glasses);
        boolean chestActive = upgrades.isChestVisionActive();
        boolean structActive = upgrades.isStructureSightActive();

        UUID uuid = player.getUUID();
        if (!chestActive && !structActive) {
            if (ACTIVE_PLAYERS.remove(uuid)) {
                PacketDistributor.sendToPlayer(player, new SunglassesVisionSyncPayload(
                    level.dimension().location(),
                    List.of(),
                    List.of(),
                    List.of()
                ));
            }
            return;
        }

        ACTIVE_PLAYERS.add(uuid);
        ServerChunkCache chunkSource = level.getChunkSource();
        BlockPos playerPos = player.blockPosition();
        int playerChunkX = playerPos.getX() >> 4;
        int playerChunkZ = playerPos.getZ() >> 4;

        List<BlockPos> unopenedLootChests = new ArrayList<>();
        List<BlockPos> normalChests = new ArrayList<>();

        if (chestActive) {
            int range = Math.max(6, Math.min(64, Config.chestVisionRange));
            double rangeSq = (double) range * range;
            int chunkRadius = (range >> 4) + 1;
            boolean includeNormal = upgrades.chestVisionAllChests();
            boolean lootrLoaded = ModList.get().isLoaded("lootr");

            for (int dx = -chunkRadius; dx <= chunkRadius; dx++) {
                for (int dz = -chunkRadius; dz <= chunkRadius; dz++) {
                    LevelChunk chunk = chunkSource.getChunkNow(playerChunkX + dx, playerChunkZ + dz);
                    if (chunk == null) {
                        continue;
                    }
                    for (BlockEntity be : chunk.getBlockEntities().values()) {
                        BlockPos pos = be.getBlockPos();
                        if (pos.distSqr(playerPos) > rangeSq) {
                            continue;
                        }
                        if (lootrLoaded && LootrCompat.isLootrBlockEntity(be)) {
                            if (LootrCompat.isUnopenedLootrFor(be, player)) {
                                if (unopenedLootChests.size() < MAX_CHESTS_PER_TYPE) {
                                    unopenedLootChests.add(pos.immutable());
                                }
                            } else if (includeNormal && normalChests.size() < MAX_CHESTS_PER_TYPE) {
                                normalChests.add(pos.immutable());
                            }
                        } else if (be instanceof RandomizableContainer rc) {
                            if (rc.getLootTable() != null) {
                                if (unopenedLootChests.size() < MAX_CHESTS_PER_TYPE) {
                                    unopenedLootChests.add(pos.immutable());
                                }
                            } else if (includeNormal && normalChests.size() < MAX_CHESTS_PER_TYPE) {
                                normalChests.add(pos.immutable());
                            }
                        } else if (includeNormal
                            && (be instanceof ChestBlockEntity
                                || be instanceof BarrelBlockEntity
                                || be instanceof ShulkerBoxBlockEntity
                                || be instanceof DecoratedPotBlockEntity)) {
                            if (normalChests.size() < MAX_CHESTS_PER_TYPE) {
                                normalChests.add(pos.immutable());
                            }
                        }
                    }
                }
            }
        }

        List<SunglassesVisionSyncPayload.StructureMarker> structures = new ArrayList<>();
        if (structActive) {
            int viewDist = Math.min(level.getServer().getPlayerList().getViewDistance(), 16);
            Registry<Structure> structureRegistry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
            Set<String> seenStarts = new HashSet<>();

            for (int dx = -viewDist; dx <= viewDist; dx++) {
                for (int dz = -viewDist; dz <= viewDist; dz++) {
                    LevelChunk chunk = chunkSource.getChunkNow(playerChunkX + dx, playerChunkZ + dz);
                    if (chunk == null) {
                        continue;
                    }
                    Map<Structure, StructureStart> starts = chunk.getAllStarts();
                    if (starts.isEmpty()) {
                        continue;
                    }
                    for (Map.Entry<Structure, StructureStart> entry : starts.entrySet()) {
                        StructureStart start = entry.getValue();
                        if (start == null || !start.isValid()) {
                            continue;
                        }
                        ResourceLocation structId = structureRegistry.getKey(entry.getKey());
                        if (structId == null) {
                            continue;
                        }
                        String dedupeKey = structId + "|" + start.getChunkPos().toLong();
                        if (!seenStarts.add(dedupeKey)) {
                            continue;
                        }
                        BoundingBox bb = start.getBoundingBox();
                        BlockPos center = bb.getCenter();
                        String prettyName = LootTableStructureResolver.formatStructureName(structId);
                        structures.add(new SunglassesVisionSyncPayload.StructureMarker(center.immutable(), prettyName));
                    }
                }
            }

            if (structures.size() > MAX_STRUCTURES) {
                structures.sort(Comparator.comparingDouble(m -> m.center().distSqr(playerPos)));
                structures = new ArrayList<>(structures.subList(0, MAX_STRUCTURES));
            }
        }

        PacketDistributor.sendToPlayer(player, new SunglassesVisionSyncPayload(
            level.dimension().location(),
            unopenedLootChests,
            normalChests,
            structures
        ));
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        ACTIVE_PLAYERS.remove(event.getEntity().getUUID());
    }
}
