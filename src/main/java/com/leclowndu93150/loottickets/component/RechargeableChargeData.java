package com.leclowndu93150.loottickets.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Reusable rechargeable charge pool stored on an item stack (used by the Endless Glowberry Torch
 * and planned for the unified Ticket Wand charge pool). Stores the charge count at the last
 * update tick so charges regenerate smoothly over time without breaking the item at 0.
 */
public record RechargeableChargeData(int charges, long lastUpdateTick) {

    public static final Codec<RechargeableChargeData> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            Codec.INT.fieldOf("charges").forGetter(RechargeableChargeData::charges),
            Codec.LONG.fieldOf("last_update_tick").forGetter(RechargeableChargeData::lastUpdateTick)
        ).apply(instance, RechargeableChargeData::new)
    );

    public static final StreamCodec<ByteBuf, RechargeableChargeData> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT,
        RechargeableChargeData::charges,
        ByteBufCodecs.VAR_LONG,
        RechargeableChargeData::lastUpdateTick,
        RechargeableChargeData::new
    );

    /**
     * Computes the effective charge count at {@code gameTime}, clamped to {@code [0, maxCharges]}.
     */
    public int computeCurrentCharges(long gameTime, int maxCharges, int rechargeTicksPerCharge) {
        if (maxCharges <= 0) {
            return 0;
        }
        int clamped = Math.max(0, Math.min(maxCharges, this.charges));
        if (clamped >= maxCharges || rechargeTicksPerCharge <= 0) {
            return maxCharges;
        }
        long elapsed = gameTime - this.lastUpdateTick;
        if (elapsed <= 0L) {
            return clamped;
        }
        long regened = elapsed / rechargeTicksPerCharge;
        if (regened <= 0L) {
            return clamped;
        }
        return (int) Math.min((long) maxCharges, clamped + regened);
    }

    /**
     * Returns an updated snapshot after advancing regen to {@code gameTime}, preserving fractional
     * recharge progress toward the next charge. Returns {@code null} once full so callers can
     * remove the component cleanly.
     */
    public RechargeableChargeData refresh(long gameTime, int maxCharges, int rechargeTicksPerCharge) {
        int current = computeCurrentCharges(gameTime, maxCharges, rechargeTicksPerCharge);
        if (current >= maxCharges) {
            return null;
        }
        if (current == this.charges) {
            // Keep original anchor if clock went backwards or didn't cross a recharge boundary
            if (gameTime < this.lastUpdateTick) {
                return new RechargeableChargeData(current, gameTime);
            }
            return this;
        }
        long gained = current - Math.max(0, this.charges);
        long newAnchor = this.lastUpdateTick + gained * rechargeTicksPerCharge;
        if (newAnchor > gameTime) {
            newAnchor = gameTime;
        }
        return new RechargeableChargeData(current, newAnchor);
    }

    /**
     * Consumes one charge at {@code gameTime} while preserving any fractional progress toward the
     * next regrown charge. Returns {@code null} if 0 charges are available.
     */
    public static RechargeableChargeData consumeOne(
        RechargeableChargeData existing,
        long gameTime,
        int maxCharges,
        int rechargeTicksPerCharge
    ) {
        if (maxCharges <= 0) {
            return null;
        }
        if (existing == null) {
            return new RechargeableChargeData(Math.max(0, maxCharges - 1), gameTime);
        }
        int current = existing.computeCurrentCharges(gameTime, maxCharges, rechargeTicksPerCharge);
        if (current <= 0) {
            return null;
        }
        if (current >= maxCharges) {
            return new RechargeableChargeData(maxCharges - 1, gameTime);
        }
        long gained = current - Math.max(0, existing.charges());
        long preservedAnchor = rechargeTicksPerCharge > 0
            ? existing.lastUpdateTick() + gained * rechargeTicksPerCharge
            : gameTime;
        if (preservedAnchor > gameTime || preservedAnchor < 0L) {
            preservedAnchor = gameTime;
        }
        return new RechargeableChargeData(current - 1, preservedAnchor);
    }

    /**
     * Returns ticks remaining until the next charge regrows (0 if already full).
     */
    public int ticksUntilNextCharge(long gameTime, int maxCharges, int rechargeTicksPerCharge) {
        if (maxCharges <= 0 || rechargeTicksPerCharge <= 0) {
            return 0;
        }
        int current = computeCurrentCharges(gameTime, maxCharges, rechargeTicksPerCharge);
        if (current >= maxCharges) {
            return 0;
        }
        long elapsed = Math.max(0L, gameTime - this.lastUpdateTick);
        long rem = rechargeTicksPerCharge - (elapsed % rechargeTicksPerCharge);
        return (int) Math.max(1L, rem);
    }
}
