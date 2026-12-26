package com.leclowndu93150.loottickets.registry;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.component.GlowMarkerData;
import com.leclowndu93150.loottickets.component.LootTicketData;
import com.leclowndu93150.loottickets.component.RechargeableChargeData;
import com.leclowndu93150.loottickets.component.SpawnerTicketData;
import com.leclowndu93150.loottickets.component.SunglassesUpgrades;
import com.leclowndu93150.loottickets.component.UnchartedMapData;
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

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UnchartedMapData>> UNCHARTED_MAP_DATA =
        DATA_COMPONENTS.register("uncharted_map_data", () ->
            DataComponentType.<UnchartedMapData>builder()
                .persistent(UnchartedMapData.CODEC)
                .networkSynchronized(UnchartedMapData.STREAM_CODEC)
                .build()
        );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<RechargeableChargeData>> ITEM_CHARGES =
        DATA_COMPONENTS.register("item_charges", () ->
            DataComponentType.<RechargeableChargeData>builder()
                .persistent(RechargeableChargeData.CODEC)
                .networkSynchronized(RechargeableChargeData.STREAM_CODEC)
                .build()
        );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<com.leclowndu93150.loottickets.component.WandUpgrades>> WAND_UPGRADES =
        DATA_COMPONENTS.register("wand_upgrades", () ->
            DataComponentType.<com.leclowndu93150.loottickets.component.WandUpgrades>builder()
                .persistent(com.leclowndu93150.loottickets.component.WandUpgrades.CODEC)
                .networkSynchronized(com.leclowndu93150.loottickets.component.WandUpgrades.STREAM_CODEC)
                .build()
        );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<com.leclowndu93150.loottickets.component.StructureBagData>> STRUCTURE_BAG_DATA =
        DATA_COMPONENTS.register("structure_bag_data", () ->
            DataComponentType.<com.leclowndu93150.loottickets.component.StructureBagData>builder()
                .persistent(com.leclowndu93150.loottickets.component.StructureBagData.CODEC)
                .networkSynchronized(com.leclowndu93150.loottickets.component.StructureBagData.STREAM_CODEC)
                .build()
        );
}
