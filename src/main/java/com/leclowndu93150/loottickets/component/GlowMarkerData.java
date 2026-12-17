package com.leclowndu93150.loottickets.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.DyeColor;

/**
 * Glow Marker configuration stored on the item stack and mirrored onto placed symbol/text marks.
 * Separates Symbol mode (chunk-baked, zero BER cost) and Text mode (optimized 1x1 BER) cleanly,
 * with 16 vanilla dye colors and 4 in-block sizes (S / M / L / XL).
 */
public record GlowMarkerData(
    int mode,
    String symbolId,
    int dyeColorId,
    String text,
    int size
) {
    public static final int MODE_SYMBOL = 0;
    public static final int MODE_TEXT = 1;

    public static final int MAX_TEXT_LENGTH = 120;
    public static final int MAX_TEXT_LINES = 6;
    public static final int SIZE_SMALL = 0;
    public static final int SIZE_MEDIUM = 1;
    public static final int SIZE_LARGE = 2;
    public static final int SIZE_XL = 3;

    public static final GlowMarkerData DEFAULT = new GlowMarkerData(
        MODE_SYMBOL,
        GlowMarkerSymbol.ARROW_FORWARD.getId(),
        DyeColor.YELLOW.getId(),
        "",
        SIZE_LARGE
    );

    public static final Codec<GlowMarkerData> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            Codec.INT.optionalFieldOf("mode", MODE_SYMBOL).forGetter(GlowMarkerData::mode),
            Codec.STRING.optionalFieldOf("symbol", GlowMarkerSymbol.ARROW_FORWARD.getId()).forGetter(GlowMarkerData::symbolId),
            Codec.INT.optionalFieldOf("color", DyeColor.YELLOW.getId()).forGetter(GlowMarkerData::dyeColorId),
            Codec.STRING.optionalFieldOf("text", "").forGetter(GlowMarkerData::text),
            Codec.INT.optionalFieldOf("size", SIZE_LARGE).forGetter(GlowMarkerData::size)
        ).apply(instance, GlowMarkerData::new)
    );

    public static final StreamCodec<ByteBuf, GlowMarkerData> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, GlowMarkerData::mode,
        ByteBufCodecs.STRING_UTF8, GlowMarkerData::symbolId,
        ByteBufCodecs.VAR_INT, GlowMarkerData::dyeColorId,
        ByteBufCodecs.STRING_UTF8, GlowMarkerData::text,
        ByteBufCodecs.VAR_INT, GlowMarkerData::size,
        GlowMarkerData::new
    );

    public GlowMarkerData sanitized() {
        int validMode = (this.mode == MODE_TEXT) ? MODE_TEXT : MODE_SYMBOL;
        GlowMarkerSymbol validSym = GlowMarkerSymbol.byId(this.symbolId);
        int validColor = Math.max(0, Math.min(15, this.dyeColorId));
        int validSize = Math.max(SIZE_SMALL, Math.min(SIZE_XL, this.size));
        String cleanText = this.text == null ? "" : this.text.replace("\r\n", "\n").replace('\r', '\n');
        if (cleanText.length() > MAX_TEXT_LENGTH) {
            cleanText = cleanText.substring(0, MAX_TEXT_LENGTH);
        }
        return new GlowMarkerData(validMode, validSym.getId(), validColor, cleanText, validSize);
    }

    public boolean isTextMode() {
        return this.mode == MODE_TEXT;
    }

    public boolean isSymbolMode() {
        return this.mode != MODE_TEXT;
    }

    public boolean hasText() {
        return this.text != null && !this.text.isBlank();
    }

    public GlowMarkerSymbol getSymbol() {
        return GlowMarkerSymbol.byId(this.symbolId);
    }

    public DyeColor getDyeColor() {
        return DyeColor.byId(Math.max(0, Math.min(15, this.dyeColorId)));
    }

    public int getGlowRgb() {
        return getGlowRgbForDye(getDyeColor());
    }

    public int getOutlineRgb() {
        DyeColor dye = getDyeColor();
        if (dye == DyeColor.BLACK) {
            return 0x5C6478;
        }
        int rgb = getGlowRgbForDye(dye);
        int r = (int) (((rgb >> 16) & 0xFF) * 0.28F);
        int g = (int) (((rgb >> 8) & 0xFF) * 0.28F);
        int b = (int) ((rgb & 0xFF) * 0.28F);
        return (r << 16) | (g << 8) | b;
    }

    /**
     * In-block symbol scale (fraction of 1.0 block width/height) shared by the baked model and GUI preview.
     */
    public static float getSymbolWorldSize(int size) {
        return switch (size) {
            case SIZE_SMALL -> 0.48F;
            case SIZE_MEDIUM -> 0.68F;
            case SIZE_XL -> 0.94F;
            default -> 0.84F; // SIZE_LARGE
        };
    }

    public static int getGlowRgbForDye(DyeColor dye) {
        return switch (dye) {
            case WHITE -> 0xF8FAFF;
            case ORANGE -> 0xFF8C24;
            case MAGENTA -> 0xEC52E0;
            case LIGHT_BLUE -> 0x56CCFF;
            case YELLOW -> 0xFFE246;
            case LIME -> 0x8CF22E;
            case PINK -> 0xFF88BE;
            case GRAY -> 0x8C96A6;
            case LIGHT_GRAY -> 0xC6CDD6;
            case CYAN -> 0x2CE6D8;
            case PURPLE -> 0xB45CFF;
            case BLUE -> 0x4D7EFF;
            case BROWN -> 0xC4844C;
            case GREEN -> 0x4ED452;
            case RED -> 0xFF4242;
            case BLACK -> 0x222630;
        };
    }

    public static String getSizeLabel(int size) {
        return switch (size) {
            case SIZE_SMALL -> "S";
            case SIZE_MEDIUM -> "M";
            case SIZE_XL -> "XL";
            default -> "L";
        };
    }

    public static String formatDyeName(DyeColor dye) {
        String[] parts = dye.getName().split("_");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append(' ');
            if (!parts[i].isEmpty()) {
                sb.append(Character.toUpperCase(parts[i].charAt(0)));
                if (parts[i].length() > 1) sb.append(parts[i].substring(1));
            }
        }
        return sb.toString();
    }

    public void saveToTag(CompoundTag tag) {
        tag.putInt("Mode", this.mode);
        tag.putString("Symbol", this.symbolId);
        tag.putInt("Color", this.dyeColorId);
        tag.putString("Text", this.text);
        tag.putInt("Size", this.size);
    }

    public static GlowMarkerData loadFromTag(CompoundTag tag) {
        if (!tag.contains("Mode") && !tag.contains("Symbol") && !tag.contains("Text")) {
            return DEFAULT;
        }
        return new GlowMarkerData(
            tag.getInt("Mode"),
            tag.getString("Symbol"),
            tag.contains("Color") ? tag.getInt("Color") : DyeColor.YELLOW.getId(),
            tag.getString("Text"),
            tag.contains("Size") ? tag.getInt("Size") : SIZE_LARGE
        ).sanitized();
    }
}
