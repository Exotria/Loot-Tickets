package com.leclowndu93150.loottickets.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Stackable modular upgrades applied to Chilled Sunglasses via crafting.
 * Any combination of upgrades can be added in any order without conflicting.
 */
public record SunglassesUpgrades(
    boolean blindnessImmunity,
    boolean gogglesOfRevealing,
    boolean clearUnderwater,
    boolean clearLava,
    boolean mobOutlines,
    boolean mobOutlinesEnabled
) {
    public static final SunglassesUpgrades EMPTY = new SunglassesUpgrades(false, false, false, false, false, true);

    public static final Codec<SunglassesUpgrades> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            Codec.BOOL.optionalFieldOf("blindness_immunity", false).forGetter(SunglassesUpgrades::blindnessImmunity),
            Codec.BOOL.optionalFieldOf("goggles_of_revealing", false).forGetter(SunglassesUpgrades::gogglesOfRevealing),
            Codec.BOOL.optionalFieldOf("clear_underwater", false).forGetter(SunglassesUpgrades::clearUnderwater),
            Codec.BOOL.optionalFieldOf("clear_lava", false).forGetter(SunglassesUpgrades::clearLava),
            Codec.BOOL.optionalFieldOf("mob_outlines", false).forGetter(SunglassesUpgrades::mobOutlines),
            Codec.BOOL.optionalFieldOf("mob_outlines_enabled", true).forGetter(SunglassesUpgrades::mobOutlinesEnabled)
        ).apply(instance, SunglassesUpgrades::new)
    );

    public static final StreamCodec<ByteBuf, SunglassesUpgrades> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, SunglassesUpgrades::blindnessImmunity,
        ByteBufCodecs.BOOL, SunglassesUpgrades::gogglesOfRevealing,
        ByteBufCodecs.BOOL, SunglassesUpgrades::clearUnderwater,
        ByteBufCodecs.BOOL, SunglassesUpgrades::clearLava,
        ByteBufCodecs.BOOL, SunglassesUpgrades::mobOutlines,
        ByteBufCodecs.BOOL, SunglassesUpgrades::mobOutlinesEnabled,
        SunglassesUpgrades::new
    );

    public boolean hasAny() {
        return this.blindnessImmunity
            || this.gogglesOfRevealing
            || this.clearUnderwater
            || this.clearLava
            || this.mobOutlines;
    }

    public boolean isMobOutlinesActive() {
        return this.mobOutlines && this.mobOutlinesEnabled;
    }

    public SunglassesUpgrades withBlindnessImmunity() {
        return new SunglassesUpgrades(true, this.gogglesOfRevealing, this.clearUnderwater, this.clearLava, this.mobOutlines, this.mobOutlinesEnabled);
    }

    public SunglassesUpgrades withGogglesOfRevealing() {
        return new SunglassesUpgrades(this.blindnessImmunity, true, this.clearUnderwater, this.clearLava, this.mobOutlines, this.mobOutlinesEnabled);
    }

    public SunglassesUpgrades withClearUnderwater() {
        return new SunglassesUpgrades(this.blindnessImmunity, this.gogglesOfRevealing, true, this.clearLava, this.mobOutlines, this.mobOutlinesEnabled);
    }

    public SunglassesUpgrades withClearLava() {
        return new SunglassesUpgrades(this.blindnessImmunity, this.gogglesOfRevealing, this.clearUnderwater, true, this.mobOutlines, this.mobOutlinesEnabled);
    }

    public SunglassesUpgrades withMobOutlines() {
        return new SunglassesUpgrades(this.blindnessImmunity, this.gogglesOfRevealing, this.clearUnderwater, this.clearLava, true, true);
    }

    public SunglassesUpgrades withMobOutlinesEnabled(boolean enabled) {
        return new SunglassesUpgrades(this.blindnessImmunity, this.gogglesOfRevealing, this.clearUnderwater, this.clearLava, this.mobOutlines, enabled);
    }

    public SunglassesUpgrades toggleMobOutlines() {
        return withMobOutlinesEnabled(!this.mobOutlinesEnabled);
    }
}
