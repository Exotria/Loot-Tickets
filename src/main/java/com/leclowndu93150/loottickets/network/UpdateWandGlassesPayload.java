package com.leclowndu93150.loottickets.network;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.component.SunglassesUpgrades;
import com.leclowndu93150.loottickets.component.WandUpgrades;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/**
 * C2S payload sent from the unified Wand & Glasses config screen to update active mode
 * and feature toggles. The server only accepts toggle/mode fields and never lets the
 * client grant unowned upgrades.
 */
public record UpdateWandGlassesPayload(
    boolean mainHand,
    Optional<WandUpgrades> wandSettings,
    Optional<SunglassesUpgrades> glassesSettings
) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<UpdateWandGlassesPayload> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "update_wand_glasses"));

    public static final StreamCodec<ByteBuf, UpdateWandGlassesPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, UpdateWandGlassesPayload::mainHand,
        ByteBufCodecs.optional(WandUpgrades.STREAM_CODEC), UpdateWandGlassesPayload::wandSettings,
        ByteBufCodecs.optional(SunglassesUpgrades.STREAM_CODEC), UpdateWandGlassesPayload::glassesSettings,
        UpdateWandGlassesPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
