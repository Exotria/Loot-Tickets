package com.leclowndu93150.loottickets.entity;

import com.leclowndu93150.loottickets.block.WebshaftBlock;
import com.leclowndu93150.loottickets.registry.ModBlocks;
import com.leclowndu93150.loottickets.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Miniature 3D spider launched by the Silkline Slinger.
 * Phase 1 (Flight): Flies like a snowball trailing white spider silk back to the player's launch block.
 * Phase 2 (Returning): On hitting a block within 64 blocks, zips rapidly backwards along the straight
 * 3D voxel path to the launch block, spinning climbable non-sticky Webshaft blocks behind it.
 */
public class SilklineSpiderEntity extends ThrowableProjectile {

    public static final double MAX_BRIDGE_DISTANCE = 32.0;
    private static final int MAX_PATH_BLOCKS = 96;
    private static final int MAX_FLIGHT_TICKS = 100;
    private static final int TICKS_PER_BRIDGE_BLOCK = 2; // 1 block every 2 ticks (~10 blocks/sec)

    private static final DustParticleOptions SILK_DUST =
        new DustParticleOptions(new Vector3f(0.92F, 0.96F, 1.0F), 0.72F);
    private static final DustParticleOptions SILK_PUFF =
        new DustParticleOptions(new Vector3f(0.86F, 0.93F, 0.98F), 0.95F);

    private static final EntityDataAccessor<BlockPos> DATA_ANCHOR_POS =
        SynchedEntityData.defineId(SilklineSpiderEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Boolean> DATA_RETURNING =
        SynchedEntityData.defineId(SilklineSpiderEntity.class, EntityDataSerializers.BOOLEAN);

    private final List<BlockPos> bridgePath = new ArrayList<>();
    private int pathIndex = 0;
    private int placedCount = 0;
    private int returnTickCounter = 0;

    public SilklineSpiderEntity(EntityType<? extends SilklineSpiderEntity> type, Level level) {
        super(type, level);
    }

    public SilklineSpiderEntity(Level level, LivingEntity shooter, BlockPos anchorPos) {
        super(ModEntities.SILKLINE_SPIDER.get(), shooter, level);
        this.setAnchorPos(anchorPos);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_ANCHOR_POS, BlockPos.ZERO);
        builder.define(DATA_RETURNING, false);
    }

    public BlockPos getAnchorPos() {
        return this.entityData.get(DATA_ANCHOR_POS);
    }

    public void setAnchorPos(BlockPos pos) {
        this.entityData.set(DATA_ANCHOR_POS, pos.immutable());
    }

    public boolean isReturning() {
        return this.entityData.get(DATA_RETURNING);
    }

    private void setReturning(boolean returning) {
        this.entityData.set(DATA_RETURNING, returning);
    }

    @Override
    protected double getDefaultGravity() {
        return 0.03;
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        // Ignore mobs and players so stray cave mobs don't interrupt cavern bridges
        return false;
    }

    @Override
    public void tick() {
        if (this.isReturning()) {
            this.noPhysics = true;
            this.setNoGravity(true);
            this.baseTick();

            if (this.level().isClientSide) {
                if (this.tickCount % 2 == 0) {
                    this.level().addParticle(SILK_DUST, this.getX(), this.getY() + 0.12, this.getZ(), 0.0, 0.01, 0.0);
                }
                return;
            }

            if (this.level() instanceof ServerLevel serverLevel) {
                tickReturning(serverLevel);
            }
            return;
        }

        // Phase 1: Outward flight
        super.tick();

        if (this.level().isClientSide) {
            this.level().addParticle(SILK_DUST, this.getX(), this.getY() + 0.12, this.getZ(), 0.0, 0.0, 0.0);
            return;
        }

        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(SILK_DUST, this.getX(), this.getY() + 0.12, this.getZ(), 2, 0.04, 0.04, 0.04, 0.0);

            int maxDist = Math.max(8, com.leclowndu93150.loottickets.Config.silklineMaxDistance);
            int maxFlightTicks = Math.max(80, maxDist * 3 + 20);
            Vec3 anchorCenter = Vec3.atCenterOf(this.getAnchorPos());
            if (this.position().distanceToSqr(anchorCenter) > (maxDist + 4.0) * (maxDist + 4.0)
                    || this.tickCount > maxFlightTicks) {
                snapSilkLine(serverLevel);
            }
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (this.level().isClientSide || this.isReturning()) {
            return;
        }
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        BlockPos hitPos = result.getBlockPos();
        BlockState hitState = serverLevel.getBlockState(hitPos);
        BlockPos bridgeStart = hitState.canBeReplaced()
            ? hitPos
            : hitPos.relative(result.getDirection());

        BlockPos anchorPos = this.getAnchorPos();
        double distSq = bridgeStart.distSqr(anchorPos);
        double maxDist = Math.max(8, com.leclowndu93150.loottickets.Config.silklineMaxDistance);
        if (distSq > maxDist * maxDist) {
            snapSilkLine(serverLevel);
            return;
        }

        List<BlockPos> path = computeBridgePath(bridgeStart, anchorPos);
        if (path.isEmpty()) {
            this.discard();
            return;
        }

        this.bridgePath.clear();
        this.bridgePath.addAll(path);
        this.pathIndex = 0;
        this.placedCount = 0;
        this.returnTickCounter = 0;
        this.setReturning(true);
        this.setNoGravity(true);
        this.noPhysics = true;
        this.setDeltaMovement(Vec3.ZERO);

        // Snap position to the bridge start and face back toward the anchor block
        Vec3 startVec = Vec3.atCenterOf(bridgeStart);
        this.setPos(startVec.x, startVec.y + 0.15, startVec.z);
        faceToward(Vec3.atCenterOf(anchorPos));

        serverLevel.playSound(null, bridgeStart, SoundEvents.COBWEB_PLACE, SoundSource.BLOCKS, 0.75F, 1.25F);
        serverLevel.playSound(null, bridgeStart, SoundEvents.SPIDER_STEP, SoundSource.PLAYERS, 0.65F, 1.55F);
        serverLevel.sendParticles(SILK_PUFF, startVec.x, startVec.y, startVec.z, 10, 0.25, 0.25, 0.25, 0.02);
    }

    private void tickReturning(ServerLevel level) {
        if (this.bridgePath.isEmpty() || this.pathIndex >= this.bridgePath.size()) {
            finishBridge(level);
            return;
        }

        BlockPos anchorPos = this.getAnchorPos();
        Vec3 anchorCenter = Vec3.atCenterOf(anchorPos);

        // Smooth midpoint glide on odd ticks so the 3D spider scampers smoothly at 10 blocks/sec
        if (this.returnTickCounter++ % TICKS_PER_BRIDGE_BLOCK != 0) {
            BlockPos nextPos = this.bridgePath.get(this.pathIndex);
            double mx = (this.getX() + (nextPos.getX() + 0.5)) * 0.5;
            double my = (this.getY() + (nextPos.getY() + 0.55)) * 0.5;
            double mz = (this.getZ() + (nextPos.getZ() + 0.5)) * 0.5;
            this.xo = this.getX();
            this.yo = this.getY();
            this.zo = this.getZ();
            this.setPos(mx, my, mz);
            faceToward(anchorCenter);
            return;
        }

        BlockPos pos = this.bridgePath.get(this.pathIndex++);
        double tx = pos.getX() + 0.5;
        double ty = pos.getY() + 0.55;
        double tz = pos.getZ() + 0.5;

        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();
        this.setPos(tx, ty, tz);
        faceToward(anchorCenter);

        if (canPlaceWebshaft(level, pos)) {
            ServerPlayer ownerPlayer = this.getOwner() instanceof ServerPlayer sp ? sp : null;
            if (ownerPlayer == null || level.mayInteract(ownerPlayer, pos)) {
                BlockState existing = level.getBlockState(pos);
                boolean waterlogged = existing.getFluidState().getType() == Fluids.WATER;
                BlockState webState = ModBlocks.WEBSHAFT.get().defaultBlockState()
                    .setValue(WebshaftBlock.WATERLOGGED, waterlogged);
                if (com.leclowndu93150.loottickets.event.WebshaftDigManager.tryPlaceWithClaimCheck(
                        level, this.getOwner(), pos, existing, webState, net.minecraft.core.Direction.UP)) {
                    level.gameEvent(this.getOwner(), GameEvent.BLOCK_PLACE, pos);
                    this.placedCount++;

                    if (this.placedCount % 2 == 1) {
                        float pitch = 1.0F + Math.min(0.65F, this.placedCount * 0.015F);
                        level.playSound(null, pos, SoundEvents.COBWEB_PLACE, SoundSource.BLOCKS, 0.55F, pitch);
                    }
                    if (this.placedCount % 3 == 0) {
                        level.playSound(null, pos, SoundEvents.SPIDER_STEP, SoundSource.PLAYERS, 0.35F, 1.55F);
                    }
                    level.sendParticles(SILK_PUFF, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 0.22, 0.18, 0.22, 0.01);
                }
            }
        } else {
            level.sendParticles(SILK_DUST, tx, ty, tz, 2, 0.12, 0.12, 0.12, 0.01);
        }

        if (this.pathIndex >= this.bridgePath.size()) {
            finishBridge(level);
        }
    }

    private void finishBridge(ServerLevel level) {
        BlockPos anchorPos = this.getAnchorPos();
        level.playSound(null, anchorPos, SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 0.6F, 1.3F);
        level.playSound(null, anchorPos, SoundEvents.SPIDER_STEP, SoundSource.PLAYERS, 0.55F, 1.65F);
        level.sendParticles(
            SILK_PUFF,
            anchorPos.getX() + 0.5, anchorPos.getY() + 1.05, anchorPos.getZ() + 0.5,
            8, 0.25, 0.2, 0.25, 0.02
        );
        this.discard();
    }

    private void snapSilkLine(ServerLevel level) {
        level.playSound(null, this.blockPosition(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 0.65F, 0.7F);
        level.sendParticles(SILK_PUFF, this.getX(), this.getY(), this.getZ(), 8, 0.2, 0.2, 0.2, 0.03);
        if (this.getOwner() instanceof ServerPlayer player) {
            player.displayClientMessage(
                Component.translatable(
                        "message.loottickets.silkline_slinger.too_far",
                        Math.max(8, com.leclowndu93150.loottickets.Config.silklineMaxDistance)
                    )
                    .withStyle(ChatFormatting.YELLOW),
                true
            );
        }
        this.discard();
    }

    private void faceToward(Vec3 target) {
        double dx = target.x - this.getX();
        double dy = target.y - this.getY();
        double dz = target.z - this.getZ();
        double horiz = Math.sqrt(dx * dx + dz * dz);
        if (horiz > 1.0E-4 || Math.abs(dy) > 1.0E-4) {
            float yaw = (float) (Mth.atan2(dx, dz) * (180.0 / Math.PI));
            float pitch = (float) (Mth.atan2(dy, horiz) * (180.0 / Math.PI));
            this.setYRot(yaw);
            this.setXRot(pitch);
            this.yRotO = yaw;
            this.xRotO = pitch;
        }
    }

    private static boolean canPlaceWebshaft(ServerLevel level, BlockPos pos) {
        if (!level.isInWorldBounds(pos) || !level.isLoaded(pos)) {
            return false;
        }
        if (level.getBlockEntity(pos) != null) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (state.is(ModBlocks.WEBSHAFT.get())) {
            return false;
        }
        if (state.getFluidState().is(FluidTags.LAVA)) {
            return false;
        }
        return state.isAir() || state.canBeReplaced();
    }

    /**
     * 6-connected Amanatides & Woo 3D voxel line traversal from {@code start} back to {@code end}.
     * Guarantees every consecutive step is face-adjacent so diagonal and sloped bridges have zero corner gaps.
     */
    public static List<BlockPos> computeBridgePath(BlockPos start, BlockPos end) {
        List<BlockPos> path = new ArrayList<>();
        int x = start.getX();
        int y = start.getY();
        int z = start.getZ();
        int ex = end.getX();
        int ey = end.getY();
        int ez = end.getZ();

        path.add(start.immutable());

        int totalSteps = Math.abs(ex - x) + Math.abs(ey - y) + Math.abs(ez - z);
        if (totalSteps == 0) {
            return path;
        }

        int stepX = Integer.compare(ex, x);
        int stepY = Integer.compare(ey, y);
        int stepZ = Integer.compare(ez, z);

        double tDeltaX = (stepX == 0) ? Double.POSITIVE_INFINITY : 1.0 / Math.abs(ex - x);
        double tDeltaY = (stepY == 0) ? Double.POSITIVE_INFINITY : 1.0 / Math.abs(ey - y);
        double tDeltaZ = (stepZ == 0) ? Double.POSITIVE_INFINITY : 1.0 / Math.abs(ez - z);

        double tMaxX = (stepX == 0) ? Double.POSITIVE_INFINITY : 0.5 * tDeltaX;
        double tMaxY = (stepY == 0) ? Double.POSITIVE_INFINITY : 0.5 * tDeltaY;
        double tMaxZ = (stepZ == 0) ? Double.POSITIVE_INFINITY : 0.5 * tDeltaZ;

        int maxPathBlocks = Math.max(MAX_PATH_BLOCKS, Math.max(8, com.leclowndu93150.loottickets.Config.silklineMaxDistance) * 3);
        int maxSteps = Math.min(totalSteps, maxPathBlocks - 1);
        for (int i = 0; i < maxSteps; i++) {
            if (tMaxX <= tMaxY && tMaxX <= tMaxZ) {
                x += stepX;
                tMaxX += tDeltaX;
            } else if (tMaxZ <= tMaxY) {
                z += stepZ;
                tMaxZ += tDeltaZ;
            } else {
                y += stepY;
                tMaxY += tDeltaY;
            }
            path.add(new BlockPos(x, y, z));
        }
        return path;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putLong("AnchorPos", this.getAnchorPos().asLong());
        tag.putBoolean("Returning", this.isReturning());
        tag.putInt("PathIndex", this.pathIndex);
        tag.putInt("PlacedCount", this.placedCount);
        if (!this.bridgePath.isEmpty()) {
            long[] packed = new long[this.bridgePath.size()];
            for (int i = 0; i < this.bridgePath.size(); i++) {
                packed[i] = this.bridgePath.get(i).asLong();
            }
            tag.putLongArray("BridgePath", packed);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("AnchorPos")) {
            this.setAnchorPos(BlockPos.of(tag.getLong("AnchorPos")));
        }
        this.setReturning(tag.getBoolean("Returning"));
        this.pathIndex = tag.getInt("PathIndex");
        this.placedCount = tag.getInt("PlacedCount");
        this.bridgePath.clear();
        if (tag.contains("BridgePath")) {
            for (long packed : tag.getLongArray("BridgePath")) {
                this.bridgePath.add(BlockPos.of(packed));
            }
        }
    }
}
