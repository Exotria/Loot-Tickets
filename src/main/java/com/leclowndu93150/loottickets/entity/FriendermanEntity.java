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
 * Invulnerable, unpushable Enderman courier wearing a silly party hat who speaks friendly
 * villager-style gibberish in a low Enderman voice. Picks up a Frienderman Courier Box,
 * temporarily chunkloads the player's respawn area, places it down as a permanent Frienderman
 * Chest with all contents safely intact, and teleports away.
 */
public class FriendermanEntity extends Entity {

    private static final EntityDataAccessor<Boolean> DATA_CARRYING =
        SynchedEntityData.defineId(FriendermanEntity.class, EntityDataSerializers.BOOLEAN);

    private static final int PICKUP_TICK = 35;
    private static final int DELIVER_TICK = 65;

    private static final String[] GREETINGS = {
        "Hrmm-vwoop! Special delivery coming right up!",
        "Vwoop-hrrrm! One cozy crate, headed straight home!",
        "Brrrm-hrmm! Frienderman Express is on the job!",
        "Hrr-vwoop! Hold tight, I know a shortcut through the End!"
    };

    private static final List<PendingUnforce> PENDING_UNFORCE = new CopyOnWriteArrayList<>();

    private record PendingUnforce(ResourceKey<Level> dimension, int chunkX, int chunkZ, long releaseGameTime) {}

    private int stageTicks = 0;
    private boolean hasPickedUp = false;
    private UUID ownerUuid = null;
    private BlockPos boxPos = BlockPos.ZERO;
    private ResourceKey<Level> destDimension = Level.OVERWORLD;
    private BlockPos destPos = BlockPos.ZERO;
    private NonNullList<ItemStack> carriedItems = NonNullList.withSize(FriendermanBoxBlockEntity.SLOT_COUNT, ItemStack.EMPTY);

    public FriendermanEntity(EntityType<? extends FriendermanEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static FriendermanEntity summonForBox(ServerLevel level, BlockPos boxPos, ServerPlayer owner) {
        FriendermanEntity entity = new FriendermanEntity(ModEntities.FRIENDERMAN.get(), level);
        BlockPos standPos = findStandSpotNear(level, boxPos, owner);
        double dx = (boxPos.getX() + 0.5) - (standPos.getX() + 0.5);
        double dz = (boxPos.getZ() + 0.5) - (standPos.getZ() + 0.5);
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);

        entity.moveTo(standPos.getX() + 0.5, standPos.getY(), standPos.getZ() + 0.5, yaw, 0.0F);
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

    private static BlockPos findStandSpotNear(ServerLevel level, BlockPos boxPos, ServerPlayer owner) {
        Direction[] dirs = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
        for (Direction d : dirs) {
            BlockPos p = boxPos.relative(d);
            if (level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir() && level.getBlockState(p.above(2)).isAir()) {
                return p;
            }
        }
        return boxPos.above();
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

        if (!this.hasPickedUp && this.stageTicks >= PICKUP_TICK) {
            performPickup(serverLevel);
        }

        if (this.stageTicks >= DELIVER_TICK) {
            performDelivery(serverLevel);
            this.discard();
        }
    }

    private void performPickup(ServerLevel level) {
        this.hasPickedUp = true;
        if (level.isLoaded(this.boxPos) && level.getBlockEntity(this.boxPos) instanceof FriendermanBoxBlockEntity be) {
            this.carriedItems = be.takeAllForDelivery();
            level.removeBlock(this.boxPos, false);
        }
        this.entityData.set(DATA_CARRYING, true);
        level.playSound(null, this.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0F, 0.50F);
        level.playSound(null, this.blockPosition(), SoundEvents.ENDERMAN_AMBIENT, SoundSource.NEUTRAL, 0.45F, 1.35F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.8, this.getZ(), 12, 0.4, 0.4, 0.4, 0.05);
    }

    private void performDelivery(ServerLevel originLevel) {
        MinecraftServer server = originLevel.getServer();
        ServerLevel destLevel = server.getLevel(this.destDimension);
        if (destLevel == null) {
            destLevel = server.overworld();
            this.destDimension = Level.OVERWORLD;
        }

        ChunkPos chunkPos = new ChunkPos(this.destPos);
        boolean alreadyForced = destLevel.getForcedChunks().contains(chunkPos.toLong());
        if (!alreadyForced) {
            destLevel.setChunkForced(chunkPos.x, chunkPos.z, true);
            PENDING_UNFORCE.add(new PendingUnforce(this.destDimension, chunkPos.x, chunkPos.z, destLevel.getGameTime() + 40L));
        }

        // Force-load destination chunk synchronously so block placement is guaranteed
        destLevel.getChunk(chunkPos.x, chunkPos.z);

        BlockPos placePos = findSafeDeliverySpot(destLevel, this.destPos);
        Direction facing = Direction.NORTH;
        if (placePos.getX() != this.destPos.getX() || placePos.getZ() != this.destPos.getZ()) {
            facing = Direction.getNearest(
                this.destPos.getX() - placePos.getX(),
                0.0,
                this.destPos.getZ() - placePos.getZ()
            );
            if (facing.getAxis() == Direction.Axis.Y) {
                facing = Direction.NORTH;
            }
        }

        BlockState chestState = ModBlocks.FRIENDERMAN_CHEST.get().defaultBlockState()
            .setValue(FriendermanChestBlock.FACING, facing);
        boolean placed = destLevel.setBlock(placePos, chestState, 3);
        if (placed && destLevel.getBlockEntity(placePos) instanceof FriendermanChestBlockEntity chestBe) {
            chestBe.loadDeliveredContents(this.carriedItems);
        } else {
            // Absolute safety fallback: never destroy items
            for (ItemStack stack : this.carriedItems) {
                if (!stack.isEmpty()) {
                    Containers.dropItemStack(destLevel, placePos.getX() + 0.5, placePos.getY() + 0.5, placePos.getZ() + 0.5, stack);
                }
            }
        }

        originLevel.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY() + 1.4, this.getZ(), 32, 0.5, 0.9, 0.5, 0.35);
        originLevel.playSound(null, this.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 1.0F, 1.0F);

        destLevel.sendParticles(ParticleTypes.PORTAL, placePos.getX() + 0.5, placePos.getY() + 0.8, placePos.getZ() + 0.5, 30, 0.45, 0.45, 0.45, 0.25);
        destLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, placePos.getX() + 0.5, placePos.getY() + 1.1, placePos.getZ() + 0.5, 14, 0.4, 0.3, 0.4, 0.05);
        destLevel.playSound(null, placePos, SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 0.9F, 1.1F);
        destLevel.playSound(null, placePos, SoundEvents.VILLAGER_CELEBRATE, SoundSource.BLOCKS, 0.9F, 0.52F);

        if (this.ownerUuid != null) {
            ServerPlayer owner = server.getPlayerList().getPlayer(this.ownerUuid);
            if (owner != null) {
                owner.sendSystemMessage(
                    Component.literal("<Frienderman> ").withStyle(ChatFormatting.LIGHT_PURPLE)
                        .append(Component.translatable(
                            "message.loottickets.frienderman.delivered",
                            placePos.getX(), placePos.getY(), placePos.getZ()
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
        tag.putInt("StageTicks", this.stageTicks);
        tag.putBoolean("HasPickedUp", this.hasPickedUp);
        if (this.ownerUuid != null) {
            tag.putUUID("Owner", this.ownerUuid);
        }
        tag.putLong("BoxPos", this.boxPos.asLong());
        tag.putString("DestDim", this.destDimension.location().toString());
        tag.putLong("DestPos", this.destPos.asLong());
        ContainerHelper.saveAllItems(tag, this.carriedItems, this.registryAccess());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.stageTicks = tag.getInt("StageTicks");
        this.hasPickedUp = tag.getBoolean("HasPickedUp");
        this.entityData.set(DATA_CARRYING, this.hasPickedUp);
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
