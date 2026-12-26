package com.leclowndu93150.loottickets.entity;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.block.FriendermanBoxBlockEntity;
import com.leclowndu93150.loottickets.block.FriendermanChestBlock;
import com.leclowndu93150.loottickets.block.FriendermanChestBlockEntity;
import com.leclowndu93150.loottickets.registry.ModBlocks;
import com.leclowndu93150.loottickets.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Invulnerable, unpushable Enderman courier wearing a Dr. Seuss Cat in the Hat stovepipe hat
 * who speaks friendly villager-style gibberish in a low Enderman voice.
 * 4-phase delivery lifecycle:
 *  0) PHASE_ORIGIN_ARRIVE: stands at courier box, picks it up at tick 35.
 *  1) PHASE_ORIGIN_DEPART: holds courier chest until tick 65, teleports out, force-loads
 *     destination chunk, and spawns a fresh Frienderman at the destination holding the chest.
 *  2) PHASE_DEST_ARRIVE: stands visibly at destination holding the chest for 30 ticks,
 *     places down the permanent Frienderman Chest with all contents intact, and celebrates.
 *  3) PHASE_DEST_DEPART: pauses briefly (~25 ticks) admiring his work, then teleports away.
 */
public class FriendermanEntity extends Entity {

    private static final EntityDataAccessor<Boolean> DATA_CARRYING =
        SynchedEntityData.defineId(FriendermanEntity.class, EntityDataSerializers.BOOLEAN);

    private static final int PHASE_ORIGIN_ARRIVE = 0;
    private static final int PHASE_ORIGIN_DEPART = 1;
    private static final int PHASE_DEST_ARRIVE = 2;
    private static final int PHASE_DEST_DEPART = 3;

    private static final int PICKUP_TICK = 30;
    private static final int ORIGIN_DEPART_TICK = 75;
    private static final int DEST_PLACE_TICK = 40;
    private static final int DEST_DEPART_TICK = 25;

    private static final String[] GREETINGS = {
        "Hrmm-vwoop! Special delivery coming right up!",
        "Vwoop-hrrrm! One cozy crate, headed straight home!",
        "Brrrm-hrmm! Frienderman Express is on the job!",
        "Hrr-vwoop! Hold tight, I know a shortcut through the End!"
    };

    private static final List<PendingUnforce> PENDING_UNFORCE = new CopyOnWriteArrayList<>();

    private record PendingUnforce(ResourceKey<Level> dimension, int chunkX, int chunkZ, long releaseGameTime) {}

    private int phase = PHASE_ORIGIN_ARRIVE;
    private int stageTicks = 0;
    private UUID ownerUuid = null;
    private BlockPos boxPos = BlockPos.ZERO;
    private ResourceKey<Level> destDimension = Level.OVERWORLD;
    private BlockPos destPos = BlockPos.ZERO;
    private BlockPos placePos = BlockPos.ZERO;
    private Direction placeFacing = Direction.NORTH;
    private NonNullList<ItemStack> carriedItems = NonNullList.withSize(FriendermanBoxBlockEntity.SLOT_COUNT, ItemStack.EMPTY);

    public FriendermanEntity(EntityType<? extends FriendermanEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static FriendermanEntity summonForBox(ServerLevel level, BlockPos boxPos, ServerPlayer owner) {
        FriendermanEntity entity = new FriendermanEntity(ModEntities.FRIENDERMAN.get(), level);
        BlockPos standPos = findStandSpotNear(level, boxPos);
        float yaw = computeYawFacing(standPos, boxPos);

        entity.moveTo(standPos.getX() + 0.5, standPos.getY(), standPos.getZ() + 0.5, yaw, 0.0F);
        entity.phase = PHASE_ORIGIN_ARRIVE;
        entity.ownerUuid = owner.getUUID();
        entity.boxPos = boxPos.immutable();

        BlockPos respawnPos = owner.getRespawnPosition();
        ResourceKey<Level> respawnDim = owner.getRespawnDimension();
        MinecraftServer server = level.getServer();
        ServerLevel targetLevel = server.getLevel(respawnDim);
        if (respawnPos == null || targetLevel == null) {
            targetLevel = server.overworld();
            respawnDim = Level.OVERWORLD;
            respawnPos = targetLevel.getSharedSpawnPos();
        }
        entity.destDimension = respawnDim;
        entity.destPos = respawnPos.immutable();

        level.addFreshEntity(entity);

        level.sendParticles(ParticleTypes.PORTAL, entity.getX(), entity.getY() + 1.4, entity.getZ(), 28, 0.45, 0.9, 0.45, 0.25);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, entity.getX(), entity.getY() + 2.3, entity.getZ(), 10, 0.4, 0.3, 0.4, 0.05);
        level.playSound(null, entity.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 0.9F, 1.1F);
        level.playSound(null, entity.blockPosition(), SoundEvents.VILLAGER_AMBIENT, SoundSource.NEUTRAL, 1.0F, 0.48F);

        String line = GREETINGS[level.getRandom().nextInt(GREETINGS.length)];
        owner.sendSystemMessage(Component.literal("<Frienderman> ").withStyle(ChatFormatting.LIGHT_PURPLE)
            .append(Component.literal(line).withStyle(ChatFormatting.AQUA)));
        return entity;
    }

    private static float computeYawFacing(BlockPos from, BlockPos target) {
        double dx = (target.getX() + 0.5) - (from.getX() + 0.5);
        double dz = (target.getZ() + 0.5) - (from.getZ() + 0.5);
        return (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
    }

    private static BlockPos findStandSpotNear(ServerLevel level, BlockPos targetPos) {
        Direction[] dirs = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
        for (Direction d : dirs) {
            BlockPos p = targetPos.relative(d);
            if (level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir() && level.getBlockState(p.above(2)).isAir()) {
                return p;
            }
        }
        return targetPos.above();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_CARRYING, false);
    }

    public boolean isCarryingBox() {
        return this.entityData.get(DATA_CARRYING);
    }

    @Override
    public boolean isInvulnerable() {
        return true;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        this.stageTicks++;

        if (this.level().isClientSide) {
            if (this.stageTicks % 4 == 0) {
                this.level().addParticle(
                    ParticleTypes.PORTAL,
                    this.getX() + (this.random.nextDouble() - 0.5) * 0.7,
                    this.getY() + this.random.nextDouble() * 2.4,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 0.7,
                    0.0, 0.04, 0.0
                );
            }
            return;
        }

        ServerLevel serverLevel = (ServerLevel) this.level();

        switch (this.phase) {
            case PHASE_ORIGIN_ARRIVE -> {
                if (this.stageTicks >= PICKUP_TICK) {
                    performPickup(serverLevel);
                    this.phase = PHASE_ORIGIN_DEPART;
                }
            }
            case PHASE_ORIGIN_DEPART -> {
                if (this.stageTicks >= ORIGIN_DEPART_TICK) {
                    teleportToDestination(serverLevel);
                    this.discard();
                }
            }
            case PHASE_DEST_ARRIVE -> {
                if (this.stageTicks >= DEST_PLACE_TICK) {
                    placeDeliveredChest(serverLevel);
                    this.phase = PHASE_DEST_DEPART;
                    this.stageTicks = 0;
                }
            }
            case PHASE_DEST_DEPART -> {
                if (this.stageTicks >= DEST_DEPART_TICK) {
                    serverLevel.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY() + 1.4, this.getZ(), 32, 0.5, 0.9, 0.5, 0.35);
                    serverLevel.playSound(null, this.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 0.95F, 1.05F);
                    this.discard();
                }
            }
        }
    }

    private void performPickup(ServerLevel level) {
        if (level.isLoaded(this.boxPos) && level.getBlockEntity(this.boxPos) instanceof FriendermanBoxBlockEntity be) {
            this.carriedItems = be.takeAllForDelivery();
            level.removeBlock(this.boxPos, false);
        }
        this.entityData.set(DATA_CARRYING, true);
        level.playSound(null, this.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0F, 0.50F);
        level.playSound(null, this.blockPosition(), SoundEvents.ENDERMAN_AMBIENT, SoundSource.NEUTRAL, 0.45F, 1.35F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.8, this.getZ(), 12, 0.4, 0.4, 0.4, 0.05);
    }

    private void teleportToDestination(ServerLevel originLevel) {
        MinecraftServer server = originLevel.getServer();
        ServerLevel destLevel = server.getLevel(this.destDimension);
        if (destLevel == null) {
            destLevel = server.overworld();
            this.destDimension = Level.OVERWORLD;
        }

        // Force-load destination chunk long enough for pop-in, chest placement, and pop-out
        ChunkPos chunkPos = new ChunkPos(this.destPos);
        boolean alreadyForced = destLevel.getForcedChunks().contains(chunkPos.toLong());
        if (!alreadyForced) {
            destLevel.setChunkForced(chunkPos.x, chunkPos.z, true);
            PENDING_UNFORCE.add(new PendingUnforce(this.destDimension, chunkPos.x, chunkPos.z, destLevel.getGameTime() + 160L));
        }
        destLevel.getChunk(chunkPos.x, chunkPos.z);

        BlockPos spot = findSafeDeliverySpot(destLevel, this.destPos);
        ChunkPos spotChunk = new ChunkPos(spot);
        if (!spotChunk.equals(chunkPos) && !destLevel.getForcedChunks().contains(spotChunk.toLong())) {
            destLevel.setChunkForced(spotChunk.x, spotChunk.z, true);
            PENDING_UNFORCE.add(new PendingUnforce(this.destDimension, spotChunk.x, spotChunk.z, destLevel.getGameTime() + 160L));
            destLevel.getChunk(spotChunk.x, spotChunk.z);
        }

        Direction facing = Direction.NORTH;
        if (spot.getX() != this.destPos.getX() || spot.getZ() != this.destPos.getZ()) {
            facing = Direction.getNearest(
                this.destPos.getX() - spot.getX(),
                0.0,
                this.destPos.getZ() - spot.getZ()
            );
            if (facing.getAxis() == Direction.Axis.Y) {
                facing = Direction.NORTH;
            }
        }

        // Origin departure VFX
        originLevel.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY() + 1.4, this.getZ(), 32, 0.5, 0.9, 0.5, 0.35);
        originLevel.playSound(null, this.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 1.0F, 1.0F);

        // Spawn Frienderman visibly at the delivery destination holding the courier chest
        FriendermanEntity courier = new FriendermanEntity(ModEntities.FRIENDERMAN.get(), destLevel);
        BlockPos standPos = findStandSpotNear(destLevel, spot);
        float yaw = computeYawFacing(standPos, spot);
        courier.moveTo(standPos.getX() + 0.5, standPos.getY(), standPos.getZ() + 0.5, yaw, 0.0F);
        courier.phase = PHASE_DEST_ARRIVE;
        courier.stageTicks = 0;
        courier.ownerUuid = this.ownerUuid;
        courier.boxPos = this.boxPos;
        courier.destDimension = this.destDimension;
        courier.destPos = this.destPos;
        courier.placePos = spot.immutable();
        courier.placeFacing = facing;
        courier.carriedItems = NonNullList.withSize(FriendermanBoxBlockEntity.SLOT_COUNT, ItemStack.EMPTY);
        for (int i = 0; i < Math.min(this.carriedItems.size(), courier.carriedItems.size()); i++) {
            courier.carriedItems.set(i, this.carriedItems.get(i).copy());
        }
        courier.entityData.set(DATA_CARRYING, true);
        destLevel.addFreshEntity(courier);

        // Destination pop-in VFX
        destLevel.sendParticles(ParticleTypes.PORTAL, courier.getX(), courier.getY() + 1.4, courier.getZ(), 30, 0.45, 0.9, 0.45, 0.25);
        destLevel.playSound(null, courier.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 0.95F, 1.12F);
        destLevel.playSound(null, courier.blockPosition(), SoundEvents.VILLAGER_AMBIENT, SoundSource.NEUTRAL, 0.9F, 0.50F);
    }

    private void placeDeliveredChest(ServerLevel destLevel) {
        BlockPos target = this.placePos;
        if (!isValidSpot(destLevel, target)) {
            target = findSafeDeliverySpot(destLevel, this.destPos);
        }

        BlockState chestState = ModBlocks.FRIENDERMAN_CHEST.get().defaultBlockState()
            .setValue(FriendermanChestBlock.FACING, this.placeFacing);
        boolean placed = destLevel.setBlock(target, chestState, 3);
        if (placed && destLevel.getBlockEntity(target) instanceof FriendermanChestBlockEntity chestBe) {
            chestBe.loadDeliveredContents(this.carriedItems);
        } else {
            // Absolute safety fallback: never destroy items
            for (ItemStack stack : this.carriedItems) {
                if (!stack.isEmpty()) {
                    Containers.dropItemStack(destLevel, target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5, stack);
                }
            }
        }
        this.carriedItems = NonNullList.withSize(FriendermanBoxBlockEntity.SLOT_COUNT, ItemStack.EMPTY);
        this.entityData.set(DATA_CARRYING, false);

        destLevel.sendParticles(ParticleTypes.PORTAL, target.getX() + 0.5, target.getY() + 0.8, target.getZ() + 0.5, 24, 0.45, 0.45, 0.45, 0.2);
        destLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, target.getX() + 0.5, target.getY() + 1.1, target.getZ() + 0.5, 14, 0.4, 0.3, 0.4, 0.05);
        destLevel.playSound(null, target, SoundEvents.VILLAGER_CELEBRATE, SoundSource.BLOCKS, 0.9F, 0.52F);

        if (this.ownerUuid != null) {
            ServerPlayer owner = destLevel.getServer().getPlayerList().getPlayer(this.ownerUuid);
            if (owner != null) {
                owner.sendSystemMessage(
                    Component.literal("<Frienderman> ").withStyle(ChatFormatting.LIGHT_PURPLE)
                        .append(Component.translatable(
                            "message.loottickets.frienderman.delivered",
                            target.getX(), target.getY(), target.getZ()
                        ).withStyle(ChatFormatting.GREEN))
                );
            }
        }
    }

    private static BlockPos findSafeDeliverySpot(ServerLevel level, BlockPos anchor) {
        BlockPos preferred = searchRing(level, anchor, 3, 10);
        if (preferred != null) {
            return preferred;
        }
        BlockPos fallback = searchRing(level, anchor, 1, 2);
        if (fallback != null) {
            return fallback;
        }
        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, anchor.getX() + 3, anchor.getZ());
        return new BlockPos(anchor.getX() + 3, Math.max(level.getMinBuildHeight() + 1, surfaceY), anchor.getZ());
    }

    private static BlockPos searchRing(ServerLevel level, BlockPos anchor, int minRadius, int maxRadius) {
        for (int radius = minRadius; radius <= maxRadius; radius++) {
            for (int dy = 0; dy <= 3; dy++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (Math.abs(dx) != radius && Math.abs(dz) != radius) {
                            continue;
                        }
                        BlockPos candidate = anchor.offset(dx, dy, dz);
                        if (isValidSpot(level, candidate)) {
                            return candidate;
                        }
                        if (dy > 0) {
                            BlockPos lower = anchor.offset(dx, -dy, dz);
                            if (isValidSpot(level, lower)) {
                                return lower;
                            }
                        }
                    }
                }
            }
        }
        return null;
    }

    private static boolean isValidSpot(ServerLevel level, BlockPos pos) {
        if (!level.isInWorldBounds(pos)) {
            return false;
        }
        BlockState here = level.getBlockState(pos);
        BlockState below = level.getBlockState(pos.below());
        return (here.isAir() || here.canBeReplaced())
            && here.getFluidState().isEmpty()
            && below.isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Phase", this.phase);
        tag.putInt("StageTicks", this.stageTicks);
        tag.putBoolean("Carrying", this.entityData.get(DATA_CARRYING));
        if (this.ownerUuid != null) {
            tag.putUUID("Owner", this.ownerUuid);
        }
        tag.putLong("BoxPos", this.boxPos.asLong());
        tag.putString("DestDim", this.destDimension.location().toString());
        tag.putLong("DestPos", this.destPos.asLong());
        tag.putLong("PlacePos", this.placePos.asLong());
        tag.putString("PlaceFacing", this.placeFacing.getSerializedName());
        ContainerHelper.saveAllItems(tag, this.carriedItems, this.registryAccess());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Phase")) {
            this.phase = tag.getInt("Phase");
        } else {
            this.phase = tag.getBoolean("HasPickedUp") ? PHASE_ORIGIN_DEPART : PHASE_ORIGIN_ARRIVE;
        }
        this.stageTicks = tag.getInt("StageTicks");
        boolean carrying = tag.contains("Carrying") ? tag.getBoolean("Carrying") : tag.getBoolean("HasPickedUp");
        this.entityData.set(DATA_CARRYING, carrying);
        if (tag.hasUUID("Owner")) {
            this.ownerUuid = tag.getUUID("Owner");
        }
        this.boxPos = BlockPos.of(tag.getLong("BoxPos"));
        if (tag.contains("DestDim")) {
            ResourceLocation dimId = ResourceLocation.tryParse(tag.getString("DestDim"));
            if (dimId != null) {
                this.destDimension = ResourceKey.create(Registries.DIMENSION, dimId);
            }
        }
        this.destPos = BlockPos.of(tag.getLong("DestPos"));
        this.placePos = BlockPos.of(tag.getLong("PlacePos"));
        if (tag.contains("PlaceFacing")) {
            Direction parsed = Direction.byName(tag.getString("PlaceFacing"));
            if (parsed != null && parsed.getAxis().isHorizontal()) {
                this.placeFacing = parsed;
            }
        }
        this.carriedItems = NonNullList.withSize(FriendermanBoxBlockEntity.SLOT_COUNT, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, this.carriedItems, this.registryAccess());
    }

    @EventBusSubscriber(modid = LootTickets.MODID)
    public static class ChunkUnforceTicker {
        @SubscribeEvent
        public static void onServerTick(ServerTickEvent.Post event) {
            if (PENDING_UNFORCE.isEmpty()) {
                return;
            }
            MinecraftServer server = event.getServer();
            Iterator<PendingUnforce> it = PENDING_UNFORCE.iterator();
            while (it.hasNext()) {
                PendingUnforce p = it.next();
                ServerLevel level = server.getLevel(p.dimension());
                if (level == null || level.getGameTime() >= p.releaseGameTime()) {
                    if (level != null) {
                        level.setChunkForced(p.chunkX(), p.chunkZ(), false);
                    }
                    PENDING_UNFORCE.remove(p);
                }
            }
        }
    }
}
