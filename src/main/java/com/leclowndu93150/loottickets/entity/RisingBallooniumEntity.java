package com.leclowndu93150.loottickets.entity;

import com.leclowndu93150.loottickets.block.BallooniumBlock;
import com.leclowndu93150.loottickets.registry.ModBlocks;
import com.leclowndu93150.loottickets.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Reverse falling-block entity for Balloonium that floats upward until hitting a ceiling
 * or popping cleanly at the top of the sky.
 */
public class RisingBallooniumEntity extends Entity {

    private int riseTicks = 0;

    public RisingBallooniumEntity(EntityType<? extends RisingBallooniumEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    public static RisingBallooniumEntity spawn(ServerLevel level, BlockPos pos) {
        RisingBallooniumEntity entity = new RisingBallooniumEntity(ModEntities.RISING_BALLOONIUM.get(), level);
        entity.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        entity.setDeltaMovement(0.0, 0.06, 0.0);
        entity.xo = entity.getX();
        entity.yo = entity.getY();
        entity.zo = entity.getZ();
        return entity;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    protected Entity.MovementEmission getMovementEmission() {
        return Entity.MovementEmission.NONE;
    }

    @Override
    public void tick() {
        this.riseTicks++;
        Vec3 vel = this.getDeltaMovement();
        double nextY = Math.min(0.62, vel.y + 0.045);
        this.setDeltaMovement(vel.x * 0.9, nextY, vel.z * 0.9);
        this.move(MoverType.SELF, this.getDeltaMovement());

        if (this.level().isClientSide) {
            return;
        }
        ServerLevel serverLevel = (ServerLevel) this.level();

        // Vanish with a pop if it floats past the top of the sky
        if (this.getY() >= serverLevel.getMaxBuildHeight() - 0.5 || this.riseTicks > 600) {
            BallooniumBlock.popEffects(serverLevel, this.getX(), this.getY() + 0.5, this.getZ());
            this.discard();
            return;
        }

        BlockPos currentPos = this.blockPosition();
        BlockState aboveState = serverLevel.getBlockState(currentPos.above());
        if (this.verticalCollision || !BallooniumBlock.canRiseInto(aboveState)) {
            BlockState atState = serverLevel.getBlockState(currentPos);
            if (BallooniumBlock.canRiseInto(atState)) {
                serverLevel.setBlock(currentPos, ModBlocks.BALLOONIUM.get().defaultBlockState(), 3);
            } else {
                this.spawnAtLocation(new ItemStack(ModBlocks.BALLOONIUM_ITEM.get()));
            }
            this.discard();
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.riseTicks = tag.getInt("RiseTicks");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("RiseTicks", this.riseTicks);
    }
}
