package com.leclowndu93150.loottickets.trail;

import com.leclowndu93150.loottickets.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Permanent per-dimension world SavedData storing strictly linear Trail Flag chains.
 *
 * - Survives broken flags (breaking a flag in the world does not sever the saved chain).
 * - Zero chunk loading on placement or query (pure server-side coordinate math).
 * - Supports both Follow Back (retracing home) and Follow Forward (recreating a journey).
 */
public class TrailFlagSavedData extends SavedData {

    private static final String DATA_NAME = "loottickets_trail_flags";

    public static final class FlagNode {
        public final long id;
        public final BlockPos pos;
        public long prevId;
        public long nextId;

        public FlagNode(long id, BlockPos pos, long prevId, long nextId) {
            this.id = id;
            this.pos = pos.immutable();
            this.prevId = prevId;
            this.nextId = nextId;
        }
    }

    private long nextNodeId = 1L;
    private final Map<Long, FlagNode> nodesById = new HashMap<>();
    private final Map<BlockPos, Long> nodeIdByPos = new HashMap<>();
    private final Map<UUID, Long> lastPlacedByPlayer = new HashMap<>();

    public static TrailFlagSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
            new Factory<>(TrailFlagSavedData::new, TrailFlagSavedData::load, null),
            DATA_NAME
        );
    }

    /**
     * Records a newly placed Trail Flag at {@code pos} for {@code playerId}.
     * Links linearly to the player's previous flag in this dimension if within
     * {@link Config#trailFlagMaxRange}; otherwise starts a new chain.
     *
     * @return the previous flag's position if linked, or {@code null} if this is a chain origin.
     */
    @Nullable
    public BlockPos recordPlacement(UUID playerId, BlockPos pos) {
        BlockPos immutable = pos.immutable();
        long prevId = 0L;
        BlockPos prevPos = null;

        Long lastId = lastPlacedByPlayer.get(playerId);
        if (lastId != null) {
            FlagNode prevNode = nodesById.get(lastId);
            if (prevNode != null && !prevNode.pos.equals(immutable)) {
                double maxRange = Math.max(8, Config.trailFlagMaxRange);
                if (prevNode.pos.distSqr(immutable) <= maxRange * maxRange) {
                    prevId = prevNode.id;
                    prevPos = prevNode.pos;
                }
            }
        }

        long id = nextNodeId++;
        FlagNode node = new FlagNode(id, immutable, prevId, 0L);
        nodesById.put(id, node);
        nodeIdByPos.put(immutable, id);

        if (prevId != 0L) {
            FlagNode prevNode = nodesById.get(prevId);
            if (prevNode != null) {
                prevNode.nextId = id;
            }
        }

        lastPlacedByPlayer.put(playerId, id);
        setDirty();
        return prevPos;
    }

    /**
     * Queries up to {@code maxWaypoints} positions along the permanent chain starting at {@code clickedPos},
     * walking backward ({@code forward == false}) or forward ({@code forward == true}).
     */
    public List<BlockPos> queryWaypoints(BlockPos clickedPos, boolean forward, int maxWaypoints) {
        Long startId = nodeIdByPos.get(clickedPos);
        if (startId == null) {
            return List.of();
        }
        int limit = Math.max(2, maxWaypoints);
        List<BlockPos> points = new ArrayList<>(limit);
        Set<Long> visited = new HashSet<>();
        long currId = startId;

        while (currId != 0L && points.size() < limit && visited.add(currId)) {
            FlagNode node = nodesById.get(currId);
            if (node == null) {
                break;
            }
            points.add(node.pos);
            currId = forward ? node.nextId : node.prevId;
        }
        return points;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("NextId", nextNodeId);

        ListTag nodeList = new ListTag();
        for (FlagNode node : nodesById.values()) {
            CompoundTag n = new CompoundTag();
            n.putLong("Id", node.id);
            n.putInt("X", node.pos.getX());
            n.putInt("Y", node.pos.getY());
            n.putInt("Z", node.pos.getZ());
            if (node.prevId != 0L) n.putLong("Prev", node.prevId);
            if (node.nextId != 0L) n.putLong("Next", node.nextId);
            nodeList.add(n);
        }
        tag.put("Nodes", nodeList);

        ListTag lastList = new ListTag();
        for (Map.Entry<UUID, Long> entry : lastPlacedByPlayer.entrySet()) {
            CompoundTag l = new CompoundTag();
            l.putUUID("Player", entry.getKey());
            l.putLong("NodeId", entry.getValue());
            lastList.add(l);
        }
        tag.put("LastPlaced", lastList);
        return tag;
    }

    public static TrailFlagSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        TrailFlagSavedData data = new TrailFlagSavedData();
        data.nextNodeId = Math.max(1L, tag.getLong("NextId"));

        ListTag nodeList = tag.getList("Nodes", Tag.TAG_COMPOUND);
        for (int i = 0; i < nodeList.size(); i++) {
            CompoundTag n = nodeList.getCompound(i);
            long id = n.getLong("Id");
            if (id <= 0L) continue;
            BlockPos pos = new BlockPos(n.getInt("X"), n.getInt("Y"), n.getInt("Z"));
            long prev = n.getLong("Prev");
            long next = n.getLong("Next");
            FlagNode node = new FlagNode(id, pos, prev, next);
            data.nodesById.put(id, node);
            data.nodeIdByPos.put(pos, id);
            if (id >= data.nextNodeId) {
                data.nextNodeId = id + 1L;
            }
        }

        ListTag lastList = tag.getList("LastPlaced", Tag.TAG_COMPOUND);
        for (int i = 0; i < lastList.size(); i++) {
            CompoundTag l = lastList.getCompound(i);
            if (l.hasUUID("Player")) {
                data.lastPlacedByPlayer.put(l.getUUID("Player"), l.getLong("NodeId"));
            }
        }
        return data;
    }
}
