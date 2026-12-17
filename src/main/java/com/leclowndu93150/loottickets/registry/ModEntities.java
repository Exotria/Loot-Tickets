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
}
