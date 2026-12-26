package com.leclowndu93150.loottickets.component;

import com.leclowndu93150.loottickets.LootTickets;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * Stackable modular upgrades and toggle settings applied to Chilled Sunglasses at the Prize Counter
 * or via the Creative Maximizer.
 */
public record SunglassesUpgrades(
    boolean blindnessImmunity,
    boolean gogglesOfRevealing,
    boolean clearUnderwater,
    boolean clearLava,
    boolean mobOutlines,
    boolean mobOutlinesEnabled,
    boolean chestVision,
    boolean chestVisionEnabled,
    boolean chestVisionAllChests,
    boolean structureSight,
    boolean structureSightEnabled,
    boolean trailVision,
    boolean trailVisionEnabled,
    boolean trailFollowForward,
    boolean nightVisionEnabled
) {
    public static final ResourceLocation UPGRADE_BLINDNESS_IMMUNITY =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "blindness_immunity");
    public static final ResourceLocation UPGRADE_GOGGLES_OF_REVEALING =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "goggles_of_revealing");
    public static final ResourceLocation UPGRADE_CLEAR_UNDERWATER =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "clear_underwater");
    public static final ResourceLocation UPGRADE_CLEAR_LAVA =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "clear_lava");
    public static final ResourceLocation UPGRADE_MOB_OUTLINES =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "mob_outlines");
    public static final ResourceLocation UPGRADE_CHEST_VISION =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "chest_vision");
    public static final ResourceLocation UPGRADE_STRUCTURE_SIGHT =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "structure_sight");
    public static final ResourceLocation UPGRADE_TRAIL_VISION =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "trail_vision");

    public static final SunglassesUpgrades EMPTY = new SunglassesUpgrades(
        false, false, false, false, false, true,
        false, true, false,
        false, true,
        false, true, false,
        true
    );

    public static final SunglassesUpgrades MAXED = new SunglassesUpgrades(
        true, true, true, true, true, true,
        true, true, false,
        true, true,
        true, true, false,
        true
    );

    private static final int B_BLINDNESS = 1 << 0;
    private static final int B_GOGGLES = 1 << 1;
    private static final int B_WATER = 1 << 2;
    private static final int B_LAVA = 1 << 3;
    private static final int B_MOB = 1 << 4;
    private static final int B_MOB_ON = 1 << 5;
    private static final int B_CHEST = 1 << 6;
    private static final int B_CHEST_ON = 1 << 7;
    private static final int B_CHEST_ALL = 1 << 8;
    private static final int B_STRUCT = 1 << 9;
    private static final int B_STRUCT_ON = 1 << 10;
    private static final int B_TRAIL = 1 << 11;
    private static final int B_TRAIL_ON = 1 << 12;
    private static final int B_TRAIL_FWD = 1 << 13;
    private static final int B_NV_ON = 1 << 14;

    public int toFlags() {
        int f = 0;
        if (blindnessImmunity) f |= B_BLINDNESS;
        if (gogglesOfRevealing) f |= B_GOGGLES;
        if (clearUnderwater) f |= B_WATER;
        if (clearLava) f |= B_LAVA;
        if (mobOutlines) f |= B_MOB;
        if (mobOutlinesEnabled) f |= B_MOB_ON;
        if (chestVision) f |= B_CHEST;
        if (chestVisionEnabled) f |= B_CHEST_ON;
        if (chestVisionAllChests) f |= B_CHEST_ALL;
        if (structureSight) f |= B_STRUCT;
        if (structureSightEnabled) f |= B_STRUCT_ON;
        if (trailVision) f |= B_TRAIL;
        if (trailVisionEnabled) f |= B_TRAIL_ON;
        if (trailFollowForward) f |= B_TRAIL_FWD;
        if (nightVisionEnabled) f |= B_NV_ON;
        return f;
    }

    public static SunglassesUpgrades fromFlags(int f) {
        return new SunglassesUpgrades(
            (f & B_BLINDNESS) != 0,
            (f & B_GOGGLES) != 0,
            (f & B_WATER) != 0,
            (f & B_LAVA) != 0,
            (f & B_MOB) != 0,
            (f & B_MOB_ON) != 0,
            (f & B_CHEST) != 0,
            (f & B_CHEST_ON) != 0,
            (f & B_CHEST_ALL) != 0,
            (f & B_STRUCT) != 0,
            (f & B_STRUCT_ON) != 0,
            (f & B_TRAIL) != 0,
            (f & B_TRAIL_ON) != 0,
            (f & B_TRAIL_FWD) != 0,
            (f & B_NV_ON) != 0
        );
    }

    public static final Codec<SunglassesUpgrades> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            Codec.BOOL.optionalFieldOf("blindness_immunity", false).forGetter(SunglassesUpgrades::blindnessImmunity),
            Codec.BOOL.optionalFieldOf("goggles_of_revealing", false).forGetter(SunglassesUpgrades::gogglesOfRevealing),
            Codec.BOOL.optionalFieldOf("clear_underwater", false).forGetter(SunglassesUpgrades::clearUnderwater),
            Codec.BOOL.optionalFieldOf("clear_lava", false).forGetter(SunglassesUpgrades::clearLava),
            Codec.BOOL.optionalFieldOf("mob_outlines", false).forGetter(SunglassesUpgrades::mobOutlines),
            Codec.BOOL.optionalFieldOf("mob_outlines_enabled", true).forGetter(SunglassesUpgrades::mobOutlinesEnabled),
            Codec.BOOL.optionalFieldOf("chest_vision", false).forGetter(SunglassesUpgrades::chestVision),
            Codec.BOOL.optionalFieldOf("chest_vision_enabled", true).forGetter(SunglassesUpgrades::chestVisionEnabled),
            Codec.BOOL.optionalFieldOf("chest_vision_all_chests", false).forGetter(SunglassesUpgrades::chestVisionAllChests),
            Codec.BOOL.optionalFieldOf("structure_sight", false).forGetter(SunglassesUpgrades::structureSight),
            Codec.BOOL.optionalFieldOf("structure_sight_enabled", true).forGetter(SunglassesUpgrades::structureSightEnabled),
            Codec.BOOL.optionalFieldOf("trail_vision", false).forGetter(SunglassesUpgrades::trailVision),
            Codec.BOOL.optionalFieldOf("trail_vision_enabled", true).forGetter(SunglassesUpgrades::trailVisionEnabled),
            Codec.BOOL.optionalFieldOf("trail_follow_forward", false).forGetter(SunglassesUpgrades::trailFollowForward),
            Codec.BOOL.optionalFieldOf("night_vision_enabled", true).forGetter(SunglassesUpgrades::nightVisionEnabled)
        ).apply(instance, SunglassesUpgrades::new)
    );

    public static final StreamCodec<ByteBuf, SunglassesUpgrades> STREAM_CODEC =
        ByteBufCodecs.VAR_INT.map(SunglassesUpgrades::fromFlags, SunglassesUpgrades::toFlags);

    public static boolean isKnownUpgrade(ResourceLocation id) {
        return UPGRADE_BLINDNESS_IMMUNITY.equals(id)
            || UPGRADE_GOGGLES_OF_REVEALING.equals(id)
            || UPGRADE_CLEAR_UNDERWATER.equals(id)
            || UPGRADE_CLEAR_LAVA.equals(id)
            || UPGRADE_MOB_OUTLINES.equals(id)
            || UPGRADE_CHEST_VISION.equals(id)
            || UPGRADE_STRUCTURE_SIGHT.equals(id)
            || UPGRADE_TRAIL_VISION.equals(id);
    }

    public boolean hasUpgrade(ResourceLocation id) {
        if (UPGRADE_BLINDNESS_IMMUNITY.equals(id)) return blindnessImmunity;
        if (UPGRADE_GOGGLES_OF_REVEALING.equals(id)) return gogglesOfRevealing;
        if (UPGRADE_CLEAR_UNDERWATER.equals(id)) return clearUnderwater;
        if (UPGRADE_CLEAR_LAVA.equals(id)) return clearLava;
        if (UPGRADE_MOB_OUTLINES.equals(id)) return mobOutlines;
        if (UPGRADE_CHEST_VISION.equals(id)) return chestVision;
        if (UPGRADE_STRUCTURE_SIGHT.equals(id)) return structureSight;
        if (UPGRADE_TRAIL_VISION.equals(id)) return trailVision;
        return false;
    }

    public SunglassesUpgrades withUpgrade(ResourceLocation id) {
        if (UPGRADE_BLINDNESS_IMMUNITY.equals(id)) return withBlindnessImmunity();
        if (UPGRADE_GOGGLES_OF_REVEALING.equals(id)) return withGogglesOfRevealing();
        if (UPGRADE_CLEAR_UNDERWATER.equals(id)) return withClearUnderwater();
        if (UPGRADE_CLEAR_LAVA.equals(id)) return withClearLava();
        if (UPGRADE_MOB_OUTLINES.equals(id)) return withMobOutlines();
        if (UPGRADE_CHEST_VISION.equals(id)) return withChestVision();
        if (UPGRADE_STRUCTURE_SIGHT.equals(id)) return withStructureSight();
        if (UPGRADE_TRAIL_VISION.equals(id)) return withTrailVision();
        return this;
    }

    public boolean hasAny() {
        return blindnessImmunity || gogglesOfRevealing || clearUnderwater || clearLava
            || mobOutlines || chestVision || structureSight || trailVision;
    }

    public boolean hasNonDefaultSettings() {
        return hasAny() || !nightVisionEnabled;
    }

    public boolean isMobOutlinesActive() {
        return mobOutlines && mobOutlinesEnabled;
    }

    public boolean isChestVisionActive() {
        return chestVision && chestVisionEnabled;
    }

    public boolean isStructureSightActive() {
        return structureSight && structureSightEnabled;
    }

    public boolean isTrailVisionActive() {
        return trailVision && trailVisionEnabled;
    }

    public SunglassesUpgrades withBlindnessImmunity() {
        return fromFlags(toFlags() | B_BLINDNESS);
    }

    public SunglassesUpgrades withGogglesOfRevealing() {
        return fromFlags(toFlags() | B_GOGGLES);
    }

    public SunglassesUpgrades withClearUnderwater() {
        return fromFlags(toFlags() | B_WATER);
    }

    public SunglassesUpgrades withClearLava() {
        return fromFlags(toFlags() | B_LAVA);
    }

    public SunglassesUpgrades withMobOutlines() {
        return fromFlags(toFlags() | B_MOB | B_MOB_ON);
    }

    public SunglassesUpgrades withChestVision() {
        return fromFlags(toFlags() | B_CHEST | B_CHEST_ON);
    }

    public SunglassesUpgrades withStructureSight() {
        return fromFlags(toFlags() | B_STRUCT | B_STRUCT_ON);
    }

    public SunglassesUpgrades withTrailVision() {
        return fromFlags(toFlags() | B_TRAIL | B_TRAIL_ON);
    }

    public SunglassesUpgrades withToggles(
        boolean nvOn,
        boolean mobOn,
        boolean chestOn,
        boolean chestAll,
        boolean structOn,
        boolean trailOn,
        boolean trailForward
    ) {
        return new SunglassesUpgrades(
            blindnessImmunity, gogglesOfRevealing, clearUnderwater, clearLava,
            mobOutlines, mobOn,
            chestVision, chestOn, chestAll,
            structureSight, structOn,
            trailVision, trailOn, trailForward,
            nvOn
        );
    }

    public SunglassesUpgrades toggleMobOutlines() {
        return withToggles(nightVisionEnabled, !mobOutlinesEnabled, chestVisionEnabled, chestVisionAllChests,
            structureSightEnabled, trailVisionEnabled, trailFollowForward);
    }
}
