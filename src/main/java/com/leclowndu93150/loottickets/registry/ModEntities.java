package com.leclowndu93150.loottickets.registry;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.entity.SilklineSpiderEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModEntities {

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
        DeferredRegister.create(Registries.ENTITY_TYPE, LootTickets.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<SilklineSpiderEntity>> SILKLINE_SPIDER =
        ENTITY_TYPES.register("silkline_spider", () ->
            EntityType.Builder.<SilklineSpiderEntity>of(SilklineSpiderEntity::new, MobCategory.MISC)
                .sized(0.45F, 0.35F)
                .clientTrackingRange(6)
                .updateInterval(1)
                .build("silkline_spider")
        );

    public static final DeferredHolder<EntityType<?>, EntityType<com.leclowndu93150.loottickets.entity.RisingBallooniumEntity>> RISING_BALLOONIUM =
        ENTITY_TYPES.register("rising_balloonium", () ->
            EntityType.Builder.<com.leclowndu93150.loottickets.entity.RisingBallooniumEntity>of(
                    com.leclowndu93150.loottickets.entity.RisingBallooniumEntity::new, MobCategory.MISC)
                .sized(0.98F, 0.98F)
                .clientTrackingRange(10)
                .updateInterval(1)
                .build("rising_balloonium")
        );

    public static final DeferredHolder<EntityType<?>, EntityType<com.leclowndu93150.loottickets.entity.ThrownSplashMilkEntity>> THROWN_SPLASH_MILK =
        ENTITY_TYPES.register("thrown_splash_milk", () ->
            EntityType.Builder.<com.leclowndu93150.loottickets.entity.ThrownSplashMilkEntity>of(
                    com.leclowndu93150.loottickets.entity.ThrownSplashMilkEntity::new, MobCategory.MISC)
                .sized(0.25F, 0.25F)
                .clientTrackingRange(4)
                .updateInterval(10)
                .build("thrown_splash_milk")
        );

    public static final DeferredHolder<EntityType<?>, EntityType<com.leclowndu93150.loottickets.entity.FriendermanEntity>> FRIENDERMAN =
        ENTITY_TYPES.register("frienderman", () ->
            EntityType.Builder.<com.leclowndu93150.loottickets.entity.FriendermanEntity>of(
                    com.leclowndu93150.loottickets.entity.FriendermanEntity::new, MobCategory.MISC)
                .sized(0.6F, 2.9F)
                .clientTrackingRange(8)
                .updateInterval(2)
                .fireImmune()
                .build("frienderman")
        );
}
