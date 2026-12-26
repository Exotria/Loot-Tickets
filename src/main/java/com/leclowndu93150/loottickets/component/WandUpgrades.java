package com.leclowndu93150.loottickets.component;

import com.leclowndu93150.loottickets.LootTickets;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * Stackable modular upgrades and active-mode settings stored on the Ticket Wand
 * ({@code loottickets:ticket_extractor}). Applied at the Prize Counter or via the
 * Creative Maximizer.
 */
public record WandUpgrades(
    boolean glowberryTorch,
    boolean glowMarker,
    boolean trailFlags,
    boolean webshaftWeaver,
    boolean silklineSlinger,
    boolean brushPower,
    boolean toolPickaxe,
    boolean toolShovel,
    boolean toolAxe,
    boolean toolShears,
    int toolTier, // 0 = Stone, 1 = Iron, 2 = Diamond (capped at Diamond)
    boolean silkTouch,
    WandMode activeMode,
    boolean chestExtractionEnabled,
    boolean brushEnabled,
    boolean silkTouchEnabled,
    boolean shearsEnabled
) {

    public enum WandMode {
        NONE("none", 0xFFD9B24C),
        GLOWBERRY_TORCH("glowberry_torch", 0xFFFFBB33),
        GLOW_MARKER("glow_marker", 0xFFFFEE55),
        TRAIL_FLAG("trail_flag", 0xFF44E6A8),
        WEBSHAFT_WEAVER("webshaft_weaver", 0xFF2CB5B5),
        SILKLINE_SLINGER("silkline_slinger", 0xFFE6EEF5);

        public final String id;
        public final int tipTintArgb;

        WandMode(String id, int tipTintArgb) {
            this.id = id;
            this.tipTintArgb = tipTintArgb;
        }

        public static final Codec<WandMode> CODEC = Codec.STRING.xmap(WandMode::byId, m -> m.id);
        public static final StreamCodec<ByteBuf, WandMode> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(i -> values()[Math.clamp(i, 0, values().length - 1)], Enum::ordinal);

        public static WandMode byId(String raw) {
            for (WandMode m : values()) {
                if (m.id.equals(raw)) return m;
            }
            return NONE;
        }
    }

    public static final ResourceLocation UPGRADE_GLOWBERRY_TORCH = ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "glowberry_torch");
    public static final ResourceLocation UPGRADE_GLOW_MARKER = ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "glow_marker");
    public static final ResourceLocation UPGRADE_TRAIL_FLAGS = ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "trail_flags");
    public static final ResourceLocation UPGRADE_WEBSHAFT_WEAVER = ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "webshaft_weaver");
    public static final ResourceLocation UPGRADE_SILKLINE_SLINGER = ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "silkline_slinger");
    public static final ResourceLocation UPGRADE_BRUSH_POWER = ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "brush_power");
    public static final ResourceLocation UPGRADE_TOOL_PICKAXE = ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "tool_pickaxe");
    public static final ResourceLocation UPGRADE_TOOL_SHOVEL = ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "tool_shovel");
    public static final ResourceLocation UPGRADE_TOOL_AXE = ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "tool_axe");
    public static final ResourceLocation UPGRADE_TOOL_SHEARS = ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "tool_shears");
    public static final ResourceLocation UPGRADE_TIER_IRON = ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "tier_iron");
    public static final ResourceLocation UPGRADE_TIER_DIAMOND = ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "tier_diamond");
    public static final ResourceLocation UPGRADE_SPIDER_SILK_TOUCH = ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "spider_silk_touch");

    public static final int TIER_STONE = 0;
    public static final int TIER_IRON = 1;
    public static final int TIER_DIAMOND = 2;

    public static final WandUpgrades EMPTY = new WandUpgrades(
        false, false, false, false, false, false,
        false, false, false, false, TIER_STONE, false,
        WandMode.NONE, true, true, true, true
    );

    public static final WandUpgrades MAXED = new WandUpgrades(
        true, true, true, true, true, true,
        true, true, true, true, TIER_DIAMOND, true,
        WandMode.GLOWBERRY_TORCH, true, true, true, true
    );

    // Compact bitmask encoding for clean StreamCodec + Codec readability
    private static final int BIT_GLOWBERRY = 1 << 0;
    private static final int BIT_GLOW_MARKER = 1 << 1;
    private static final int BIT_TRAIL_FLAGS = 1 << 2;
    private static final int BIT_WEBSHAFT = 1 << 3;
    private static final int BIT_SILKLINE = 1 << 4;
    private static final int BIT_BRUSH = 1 << 5;
    private static final int BIT_PICKAXE = 1 << 6;
    private static final int BIT_SHOVEL = 1 << 7;
    private static final int BIT_AXE = 1 << 8;
    private static final int BIT_SHEARS = 1 << 9;
    private static final int BIT_SILK_TOUCH = 1 << 10;
    private static final int BIT_EXTRACT_ON = 1 << 11;
    private static final int BIT_BRUSH_ON = 1 << 12;
    private static final int BIT_SILK_ON = 1 << 13;
    // Inverted bit so existing v1.4.0 saved wands default to shears enabled
    private static final int BIT_SHEARS_OFF = 1 << 14;

    public int toFlags() {
        int f = 0;
        if (glowberryTorch) f |= BIT_GLOWBERRY;
        if (glowMarker) f |= BIT_GLOW_MARKER;
        if (trailFlags) f |= BIT_TRAIL_FLAGS;
        if (webshaftWeaver) f |= BIT_WEBSHAFT;
        if (silklineSlinger) f |= BIT_SILKLINE;
        if (brushPower) f |= BIT_BRUSH;
        if (toolPickaxe) f |= BIT_PICKAXE;
        if (toolShovel) f |= BIT_SHOVEL;
        if (toolAxe) f |= BIT_AXE;
        if (toolShears) f |= BIT_SHEARS;
        if (silkTouch) f |= BIT_SILK_TOUCH;
        if (chestExtractionEnabled) f |= BIT_EXTRACT_ON;
        if (brushEnabled) f |= BIT_BRUSH_ON;
        if (silkTouchEnabled) f |= BIT_SILK_ON;
        if (!shearsEnabled) f |= BIT_SHEARS_OFF;
        return f;
    }

    public static WandUpgrades fromPacked(int flags, int tier, WandMode mode) {
        WandUpgrades raw = new WandUpgrades(
            (flags & BIT_GLOWBERRY) != 0,
            (flags & BIT_GLOW_MARKER) != 0,
            (flags & BIT_TRAIL_FLAGS) != 0,
            (flags & BIT_WEBSHAFT) != 0,
            (flags & BIT_SILKLINE) != 0,
            (flags & BIT_BRUSH) != 0,
            (flags & BIT_PICKAXE) != 0,
            (flags & BIT_SHOVEL) != 0,
            (flags & BIT_AXE) != 0,
            (flags & BIT_SHEARS) != 0,
            Math.clamp(tier, TIER_STONE, TIER_DIAMOND),
            (flags & BIT_SILK_TOUCH) != 0,
            mode != null ? mode : WandMode.NONE,
            (flags & BIT_EXTRACT_ON) != 0,
            (flags & BIT_BRUSH_ON) != 0,
            (flags & BIT_SILK_ON) != 0,
            (flags & BIT_SHEARS_OFF) == 0
        );
        return raw.sanitized();
    }

    public static final Codec<WandUpgrades> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            Codec.INT.optionalFieldOf("flags", BIT_EXTRACT_ON | BIT_BRUSH_ON | BIT_SILK_ON).forGetter(WandUpgrades::toFlags),
            Codec.INT.optionalFieldOf("tool_tier", TIER_STONE).forGetter(WandUpgrades::toolTier),
            WandMode.CODEC.optionalFieldOf("active_mode", WandMode.NONE).forGetter(WandUpgrades::activeMode)
        ).apply(instance, WandUpgrades::fromPacked)
    );

    public static final StreamCodec<ByteBuf, WandUpgrades> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, WandUpgrades::toFlags,
        ByteBufCodecs.VAR_INT, WandUpgrades::toolTier,
        WandMode.STREAM_CODEC, WandUpgrades::activeMode,
        WandUpgrades::fromPacked
    );

    public WandUpgrades sanitized() {
        WandMode safeMode = isModeAvailable(activeMode) ? activeMode : WandMode.NONE;
        int safeTier = Math.clamp(toolTier, TIER_STONE, TIER_DIAMOND);
        if (safeMode == activeMode && safeTier == toolTier) {
            return this;
        }
        return new WandUpgrades(
            glowberryTorch, glowMarker, trailFlags, webshaftWeaver, silklineSlinger, brushPower,
            toolPickaxe, toolShovel, toolAxe, toolShears, safeTier, silkTouch,
            safeMode, chestExtractionEnabled, brushEnabled, silkTouchEnabled, shearsEnabled
        );
    }

    public boolean isModeAvailable(WandMode mode) {
        return switch (mode) {
            case NONE -> true;
            case GLOWBERRY_TORCH -> glowberryTorch;
            case GLOW_MARKER -> glowMarker;
            case TRAIL_FLAG -> trailFlags;
            case WEBSHAFT_WEAVER -> webshaftWeaver;
            case SILKLINE_SLINGER -> silklineSlinger;
        };
    }

    public List<WandMode> getAvailableModes() {
        List<WandMode> modes = new ArrayList<>();
        modes.add(WandMode.NONE);
        if (glowberryTorch) modes.add(WandMode.GLOWBERRY_TORCH);
        if (glowMarker) modes.add(WandMode.GLOW_MARKER);
        if (trailFlags) modes.add(WandMode.TRAIL_FLAG);
        if (webshaftWeaver) modes.add(WandMode.WEBSHAFT_WEAVER);
        if (silklineSlinger) modes.add(WandMode.SILKLINE_SLINGER);
        return modes;
    }

    public boolean hasAnyUpgrade() {
        return glowberryTorch || glowMarker || trailFlags || webshaftWeaver || silklineSlinger
            || brushPower || toolPickaxe || toolShovel || toolAxe || toolShears
            || toolTier > TIER_STONE || silkTouch;
    }

    public boolean hasAnyMiningTool() {
        return toolPickaxe || toolShovel || toolAxe || toolShears;
    }

    public boolean hasAnySpiderUpgrade() {
        return webshaftWeaver || silklineSlinger || silkTouch;
    }

    public boolean usesChargePool() {
        return hasAnyMiningTool() || glowberryTorch || glowMarker || trailFlags || webshaftWeaver || silklineSlinger;
    }

    public static boolean isKnownUpgrade(ResourceLocation id) {
        return UPGRADE_GLOWBERRY_TORCH.equals(id)
            || UPGRADE_GLOW_MARKER.equals(id)
            || UPGRADE_TRAIL_FLAGS.equals(id)
            || UPGRADE_WEBSHAFT_WEAVER.equals(id)
            || UPGRADE_SILKLINE_SLINGER.equals(id)
            || UPGRADE_BRUSH_POWER.equals(id)
            || UPGRADE_TOOL_PICKAXE.equals(id)
            || UPGRADE_TOOL_SHOVEL.equals(id)
            || UPGRADE_TOOL_AXE.equals(id)
            || UPGRADE_TOOL_SHEARS.equals(id)
            || UPGRADE_TIER_IRON.equals(id)
            || UPGRADE_TIER_DIAMOND.equals(id)
            || UPGRADE_SPIDER_SILK_TOUCH.equals(id);
    }

    public boolean hasUpgrade(ResourceLocation id) {
        if (UPGRADE_GLOWBERRY_TORCH.equals(id)) return glowberryTorch;
        if (UPGRADE_GLOW_MARKER.equals(id)) return glowMarker;
        if (UPGRADE_TRAIL_FLAGS.equals(id)) return trailFlags;
        if (UPGRADE_WEBSHAFT_WEAVER.equals(id)) return webshaftWeaver;
        if (UPGRADE_SILKLINE_SLINGER.equals(id)) return silklineSlinger;
        if (UPGRADE_BRUSH_POWER.equals(id)) return brushPower;
        if (UPGRADE_TOOL_PICKAXE.equals(id)) return toolPickaxe;
        if (UPGRADE_TOOL_SHOVEL.equals(id)) return toolShovel;
        if (UPGRADE_TOOL_AXE.equals(id)) return toolAxe;
        if (UPGRADE_TOOL_SHEARS.equals(id)) return toolShears;
        if (UPGRADE_TIER_IRON.equals(id)) return toolTier >= TIER_IRON;
        if (UPGRADE_TIER_DIAMOND.equals(id)) return toolTier >= TIER_DIAMOND;
        if (UPGRADE_SPIDER_SILK_TOUCH.equals(id)) return silkTouch;
        return false;
    }

    public boolean canApplyUpgrade(ResourceLocation id) {
        if (!isKnownUpgrade(id) || hasUpgrade(id)) {
            return false;
        }
        // Tier upgrades require at least one unlocked mining tool; Diamond requires Iron first
        if (UPGRADE_TIER_IRON.equals(id)) {
            return hasAnyMiningTool();
        }
        if (UPGRADE_TIER_DIAMOND.equals(id)) {
            return hasAnyMiningTool() && toolTier >= TIER_IRON;
        }
        if (UPGRADE_SPIDER_SILK_TOUCH.equals(id)) {
            return hasAnyMiningTool();
        }
        return true;
    }

    public WandUpgrades withUpgrade(ResourceLocation id) {
        if (UPGRADE_GLOWBERRY_TORCH.equals(id)) {
            return new WandUpgrades(true, glowMarker, trailFlags, webshaftWeaver, silklineSlinger, brushPower,
                toolPickaxe, toolShovel, toolAxe, toolShears, toolTier, silkTouch,
                activeMode == WandMode.NONE ? WandMode.GLOWBERRY_TORCH : activeMode,
                chestExtractionEnabled, brushEnabled, silkTouchEnabled, shearsEnabled);
        }
        if (UPGRADE_GLOW_MARKER.equals(id)) {
            return new WandUpgrades(glowberryTorch, true, trailFlags, webshaftWeaver, silklineSlinger, brushPower,
                toolPickaxe, toolShovel, toolAxe, toolShears, toolTier, silkTouch,
                activeMode == WandMode.NONE ? WandMode.GLOW_MARKER : activeMode,
                chestExtractionEnabled, brushEnabled, silkTouchEnabled, shearsEnabled);
        }
        if (UPGRADE_TRAIL_FLAGS.equals(id)) {
            return new WandUpgrades(glowberryTorch, glowMarker, true, webshaftWeaver, silklineSlinger, brushPower,
                toolPickaxe, toolShovel, toolAxe, toolShears, toolTier, silkTouch,
                activeMode == WandMode.NONE ? WandMode.TRAIL_FLAG : activeMode,
                chestExtractionEnabled, brushEnabled, silkTouchEnabled, shearsEnabled);
        }
        if (UPGRADE_WEBSHAFT_WEAVER.equals(id)) {
            return new WandUpgrades(glowberryTorch, glowMarker, trailFlags, true, silklineSlinger, brushPower,
                toolPickaxe, toolShovel, toolAxe, toolShears, toolTier, silkTouch,
                activeMode == WandMode.NONE ? WandMode.WEBSHAFT_WEAVER : activeMode,
                chestExtractionEnabled, brushEnabled, silkTouchEnabled, shearsEnabled);
        }
        if (UPGRADE_SILKLINE_SLINGER.equals(id)) {
            return new WandUpgrades(glowberryTorch, glowMarker, trailFlags, webshaftWeaver, true, brushPower,
                toolPickaxe, toolShovel, toolAxe, toolShears, toolTier, silkTouch,
                activeMode == WandMode.NONE ? WandMode.SILKLINE_SLINGER : activeMode,
                chestExtractionEnabled, brushEnabled, silkTouchEnabled, shearsEnabled);
        }
        if (UPGRADE_BRUSH_POWER.equals(id)) {
            return new WandUpgrades(glowberryTorch, glowMarker, trailFlags, webshaftWeaver, silklineSlinger, true,
                toolPickaxe, toolShovel, toolAxe, toolShears, toolTier, silkTouch,
                activeMode, chestExtractionEnabled, true, silkTouchEnabled, shearsEnabled);
        }
        if (UPGRADE_TOOL_PICKAXE.equals(id)) {
            return new WandUpgrades(glowberryTorch, glowMarker, trailFlags, webshaftWeaver, silklineSlinger, brushPower,
                true, toolShovel, toolAxe, toolShears, toolTier, silkTouch,
                activeMode, chestExtractionEnabled, brushEnabled, silkTouchEnabled, shearsEnabled);
        }
        if (UPGRADE_TOOL_SHOVEL.equals(id)) {
            return new WandUpgrades(glowberryTorch, glowMarker, trailFlags, webshaftWeaver, silklineSlinger, brushPower,
                toolPickaxe, true, toolAxe, toolShears, toolTier, silkTouch,
                activeMode, chestExtractionEnabled, brushEnabled, silkTouchEnabled, shearsEnabled);
        }
        if (UPGRADE_TOOL_AXE.equals(id)) {
            return new WandUpgrades(glowberryTorch, glowMarker, trailFlags, webshaftWeaver, silklineSlinger, brushPower,
                toolPickaxe, toolShovel, true, toolShears, toolTier, silkTouch,
                activeMode, chestExtractionEnabled, brushEnabled, silkTouchEnabled, shearsEnabled);
        }
        if (UPGRADE_TOOL_SHEARS.equals(id)) {
            return new WandUpgrades(glowberryTorch, glowMarker, trailFlags, webshaftWeaver, silklineSlinger, brushPower,
                toolPickaxe, toolShovel, toolAxe, true, toolTier, silkTouch,
                activeMode, chestExtractionEnabled, brushEnabled, silkTouchEnabled, true);
        }
        if (UPGRADE_TIER_IRON.equals(id)) {
            return new WandUpgrades(glowberryTorch, glowMarker, trailFlags, webshaftWeaver, silklineSlinger, brushPower,
                toolPickaxe, toolShovel, toolAxe, toolShears, Math.max(toolTier, TIER_IRON), silkTouch,
                activeMode, chestExtractionEnabled, brushEnabled, silkTouchEnabled, shearsEnabled);
        }
        if (UPGRADE_TIER_DIAMOND.equals(id)) {
            return new WandUpgrades(glowberryTorch, glowMarker, trailFlags, webshaftWeaver, silklineSlinger, brushPower,
                toolPickaxe, toolShovel, toolAxe, toolShears, TIER_DIAMOND, silkTouch,
                activeMode, chestExtractionEnabled, brushEnabled, silkTouchEnabled, shearsEnabled);
        }
        if (UPGRADE_SPIDER_SILK_TOUCH.equals(id)) {
            return new WandUpgrades(glowberryTorch, glowMarker, trailFlags, webshaftWeaver, silklineSlinger, brushPower,
                toolPickaxe, toolShovel, toolAxe, toolShears, toolTier, true,
                activeMode, chestExtractionEnabled, brushEnabled, true, shearsEnabled);
        }
        return this;
    }

    public WandUpgrades withSettings(WandMode nextMode, boolean extractOn, boolean brushOn, boolean silkOn) {
        return withSettings(nextMode, extractOn, brushOn, silkOn, this.shearsEnabled);
    }

    public WandUpgrades withSettings(WandMode nextMode, boolean extractOn, boolean brushOn, boolean silkOn, boolean shearsOn) {
        return new WandUpgrades(
            glowberryTorch, glowMarker, trailFlags, webshaftWeaver, silklineSlinger, brushPower,
            toolPickaxe, toolShovel, toolAxe, toolShears, toolTier, silkTouch,
            isModeAvailable(nextMode) ? nextMode : WandMode.NONE,
            extractOn, brushOn, silkOn, shearsOn
        );
    }

    public String getTierName() {
        return switch (toolTier) {
            case TIER_DIAMOND -> "Diamond";
            case TIER_IRON -> "Iron";
            default -> "Stone";
        };
    }

    public int getTierCollarRgb() {
        return switch (toolTier) {
            case TIER_DIAMOND -> 0xFF4CE8E0;
            case TIER_IRON -> 0xFFD8DEE4;
            default -> 0xFF9C9C9C;
        };
    }
}
