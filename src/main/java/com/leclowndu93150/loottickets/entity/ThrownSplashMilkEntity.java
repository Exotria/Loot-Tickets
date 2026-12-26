package com.leclowndu93150.loottickets.entity;

import com.leclowndu93150.loottickets.registry.ModEntities;
import com.leclowndu93150.loottickets.registry.ModItems;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.EffectCures;

import java.util.List;

public class ThrownSplashMilkEntity extends ThrowableItemProjectile {

    private static final double SPLASH_RADIUS = 4.0;

    public ThrownSplashMilkEntity(EntityType<? extends ThrownSplashMilkEntity> type, Level level) {
        super(type, level);
    }

    public ThrownSplashMilkEntity(Level level, LivingEntity shooter) {
        super(ModEntities.THROWN_SPLASH_MILK.get(), shooter, level);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.SPLASH_MILK.get();
    }

    @Override
    protected double getDefaultGravity() {
        return 0.05;
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (this.level().isClientSide) {
            return;
        }
        ServerLevel serverLevel = (ServerLevel) this.level();
        double x = this.getX();
        double y = this.getY();
        double z = this.getZ();

        AABB box = this.getBoundingBox().inflate(SPLASH_RADIUS, 2.2, SPLASH_RADIUS);
        List<LivingEntity> targets = serverLevel.getEntitiesOfClass(LivingEntity.class, box);
        for (LivingEntity target : targets) {
            if (target.distanceToSqr(this) <= SPLASH_RADIUS * SPLASH_RADIUS) {
                target.removeEffectsCuredBy(EffectCures.MILK);
            }
        }

        serverLevel.playSound(null, x, y, z, SoundEvents.SPLASH_POTION_BREAK, SoundSource.NEUTRAL, 1.0F, 1.05F);
        serverLevel.sendParticles(
            new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.WHITE_WOOL)),
            x, y + 0.1, z, 24, 1.1, 0.35, 1.1, 0.08
        );
        serverLevel.sendParticles(ParticleTypes.CLOUD, x, y + 0.2, z, 14, 0.85, 0.25, 0.85, 0.04);
        this.discard();
    }
}
