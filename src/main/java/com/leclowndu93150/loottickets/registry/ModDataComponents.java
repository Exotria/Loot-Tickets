package com.leclowndu93150.loottickets.registry;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.component.GlowMarkerData;
import com.leclowndu93150.loottickets.component.LootTicketData;
import com.leclowndu93150.loottickets.component.SpawnerTicketData;
import com.leclowndu93150.loottickets.component.SunglassesUpgrades;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

public class ModDataComponents {

    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS =
        DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, LootTickets.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<LootTicketData>> LOOT_TICKET_DATA =
        DATA_COMPONENTS.register("loot_ticket_data", () ->
            DataComponentType.<LootTicketData>builder()
                .persistent(LootTicketData.CODEC)
                .networkSynchronized(LootTicketData.STREAM_CODEC)
                .build()
        );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SpawnerTicketData>> SPAWNER_TICKET_DATA =
        DATA_COMPONENTS.register("spawner_ticket_data", () ->
            DataComponentType.<SpawnerTicketData>builder()
                .persistent(SpawnerTicketData.CODEC)
                .networkSynchronized(SpawnerTicketData.STREAM_CODEC)
                .build()
        );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> BAG_CONTENTS =
        DATA_COMPONENTS.register("bag_contents", () ->
            DataComponentType.<ItemContainerContents>builder()
                .persistent(ItemContainerContents.CODEC)
                .networkSynchronized(ItemContainerContents.STREAM_CODEC)
                .build()
        );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<Integer>>> BAG_LOCKED_SLOTS =
        DATA_COMPONENTS.register("bag_locked_slots", () ->
            DataComponentType.<List<Integer>>builder()
                .persistent(Codec.INT.listOf())
                .networkSynchronized(ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()))
                .build()
        );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlowMarkerData>> GLOW_MARKER_DATA =
        DATA_COMPONENTS.register("glow_marker_data", () ->
            DataComponentType.<GlowMarkerData>builder()
                .persistent(GlowMarkerData.CODEC)
                .networkSynchronized(GlowMarkerData.STREAM_CODEC)
                .build()
        );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<GlowMarkerData>>> GLOW_MARKER_RECENTS =
        DATA_COMPONENTS.register("glow_marker_recents", () ->
            DataComponentType.<List<GlowMarkerData>>builder()
                .persistent(GlowMarkerData.CODEC.listOf())
                .networkSynchronized(GlowMarkerData.STREAM_CODEC.apply(ByteBufCodecs.list()))
                .build()
        );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SunglassesUpgrades>> SUNGLASSES_UPGRADES =
        DATA_COMPONENTS.register("sunglasses_upgrades", () ->
            DataComponentType.<SunglassesUpgrades>builder()
                .persistent(SunglassesUpgrades.CODEC)
                .networkSynchronized(SunglassesUpgrades.STREAM_CODEC)
                .build()
        );
}
