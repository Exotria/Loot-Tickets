package com.leclowndu93150.loottickets.client;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.block.GlowMarkBlock;
import com.leclowndu93150.loottickets.block.GlowSymbolMarkBlockEntity;
import com.leclowndu93150.loottickets.component.GlowMarkerData;
import com.leclowndu93150.loottickets.component.GlowMarkerSymbol;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;
import net.neoforged.neoforge.common.util.TriState;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Chunk-baked dynamic model for GlowSymbolMarkBlock (zero BlockEntityRenderer overhead!).
 * Emits 2 fullbright quads (drop-shadow tintIndex=1 + glowing symbol tintIndex=0) directly into
 * the static cutout chunk mesh, lazily cached per (symbol, size, facing, orientation) in a
 * thread-safe map so chunk meshing allocates zero garbage after warmup.
 */
public class GlowSymbolBakedModel extends BakedModelWrapper<BakedModel> implements IDynamicBakedModel {

    public static final ResourceLocation ATLAS_SPRITE_ID =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "block/glow_marker_symbols");

    private static final ChunkRenderTypeSet CUTOUT_ONLY = ChunkRenderTypeSet.of(RenderType.cutout());

    private static final float MAIN_OFFSET_FROM_WALL = 0.015F;
    private static final float SHADOW_OFFSET_FROM_WALL = 0.011F;

    private record CacheKey(GlowMarkerSymbol symbol, int size, Direction facing, Direction orientation) {}

    private final TextureAtlasSprite sprite;
    private final ConcurrentHashMap<CacheKey, List<BakedQuad>> quadCache = new ConcurrentHashMap<>();

    public GlowSymbolBakedModel(BakedModel originalModel, TextureAtlasSprite sprite) {
        super(originalModel);
        this.sprite = sprite;
    }

    @Override
    public boolean useAmbientOcclusion() {
        return false;
    }

    @Override
    public TriState useAmbientOcclusion(BlockState state, ModelData data, RenderType renderType) {
        return TriState.FALSE;
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        return CUTOUT_ONLY;
    }

    @Override
    public List<BakedQuad> getQuads(
        @Nullable BlockState state,
        @Nullable Direction side,
        RandomSource rand,
        ModelData extraData,
        @Nullable RenderType renderType
    ) {
        if (side != null || state == null) {
            return List.of();
        }
        if (renderType != null && renderType != RenderType.cutout()) {
            return List.of();
        }

        Direction facing = state.hasProperty(GlowMarkBlock.FACING)
            ? state.getValue(GlowMarkBlock.FACING)
            : Direction.NORTH;

        GlowSymbolMarkBlockEntity.RenderKey renderKey = extraData.get(GlowSymbolMarkBlockEntity.RENDER_KEY_PROPERTY);
        GlowMarkerSymbol sym = renderKey != null ? renderKey.symbol() : GlowMarkerSymbol.ARROW_FORWARD;
        int size = renderKey != null ? renderKey.size() : GlowMarkerData.SIZE_LARGE;
        Direction orientation = (renderKey != null && facing.getAxis() == Direction.Axis.Y)
            ? renderKey.orientation()
            : Direction.NORTH;

        CacheKey cacheKey = new CacheKey(sym, size, facing, orientation);
        return quadCache.computeIfAbsent(cacheKey, this::buildQuads);
    }

    private List<BakedQuad> buildQuads(CacheKey key) {
        float half = GlowMarkerData.getSymbolWorldSize(key.size()) * 0.5F;
        float shadowOff = Math.max(0.014F, half * 0.045F);

        Direction facing = key.facing();
        Direction orientation = key.orientation();

        // Outward normal (away from the attached wall into air)
        float nx = facing.getStepX();
        float ny = facing.getStepY();
        float nz = facing.getStepZ();

        // Right and Up basis vectors satisfying right x up = normal
        float rx, ry, rz;
        float ux, uy, uz;
        switch (facing) {
            case SOUTH -> { rx = 1; ry = 0; rz = 0; ux = 0; uy = 1; uz = 0; }
            case NORTH -> { rx = -1; ry = 0; rz = 0; ux = 0; uy = 1; uz = 0; }
            case EAST  -> { rx = 0; ry = 0; rz = -1; ux = 0; uy = 1; uz = 0; }
            case WEST  -> { rx = 0; ry = 0; rz = 1; ux = 0; uy = 1; uz = 0; }
            case UP -> {
                Direction rightDir = orientation.getClockWise();
                rx = rightDir.getStepX(); ry = 0; rz = rightDir.getStepZ();
                ux = orientation.getStepX(); uy = 0; uz = orientation.getStepZ();
            }
            case DOWN -> {
                Direction rightDir = orientation.getClockWise();
                Direction upDir = orientation.getOpposite();
                rx = rightDir.getStepX(); ry = 0; rz = rightDir.getStepZ();
                ux = upDir.getStepX(); uy = 0; uz = upDir.getStepZ();
            }
            default -> { rx = 1; ry = 0; rz = 0; ux = 0; uy = 1; uz = 0; }
        }

        GlowMarkerSymbol sym = key.symbol();
        float u0 = Mth.lerp(sym.getU0(), sprite.getU0(), sprite.getU1());
        float u1 = Mth.lerp(sym.getU1(), sprite.getU0(), sprite.getU1());
        float v0 = Mth.lerp(sym.getV0(), sprite.getV0(), sprite.getV1());
        float v1 = Mth.lerp(sym.getV1(), sprite.getV0(), sprite.getV1());

        BakedQuad shadowQuad = bakeSymbolQuad(
            facing, nx, ny, nz, rx, ry, rz, ux, uy, uz,
            SHADOW_OFFSET_FROM_WALL, shadowOff, -shadowOff, half,
            u0, v0, u1, v1, 1
        );
        BakedQuad mainQuad = bakeSymbolQuad(
            facing, nx, ny, nz, rx, ry, rz, ux, uy, uz,
            MAIN_OFFSET_FROM_WALL, 0.0F, 0.0F, half,
            u0, v0, u1, v1, 0
        );
        return List.of(shadowQuad, mainQuad);
    }

    private BakedQuad bakeSymbolQuad(
        Direction facing,
        float nx, float ny, float nz,
        float rx, float ry, float rz,
        float ux, float uy, float uz,
        float wallDist,
        float shiftR,
        float shiftU,
        float half,
        float u0, float v0, float u1, float v1,
        int tintIndex
    ) {
        // Wall surface is at center - 0.5 * normal; move outward by wallDist along normal
        float distFromCenter = wallDist - 0.5F;
        float cx = 0.5F + nx * distFromCenter + rx * shiftR + ux * shiftU;
        float cy = 0.5F + ny * distFromCenter + ry * shiftR + uy * shiftU;
        float cz = 0.5F + nz * distFromCenter + rz * shiftR + uz * shiftU;

        QuadBakingVertexConsumer baker = new QuadBakingVertexConsumer();
        baker.setSprite(this.sprite);
        baker.setDirection(facing);
        baker.setTintIndex(tintIndex);
        baker.setShade(false);
        baker.setHasAmbientOcclusion(false);

        // Counter-clockwise quad winding (TL -> BL -> BR -> TR) facing outward along +normal
        emitVertex(baker, cx - rx * half + ux * half, cy - ry * half + uy * half, cz - rz * half + uz * half, u0, v0, nx, ny, nz);
        emitVertex(baker, cx - rx * half - ux * half, cy - ry * half - uy * half, cz - rz * half - uz * half, u0, v1, nx, ny, nz);
        emitVertex(baker, cx + rx * half - ux * half, cy + ry * half - uy * half, cz + rz * half - uz * half, u1, v1, nx, ny, nz);
        emitVertex(baker, cx + rx * half + ux * half, cy + ry * half + uy * half, cz + rz * half + uz * half, u1, v0, nx, ny, nz);

        return baker.bakeQuad();
    }

    private static void emitVertex(
        QuadBakingVertexConsumer baker,
        float x, float y, float z,
        float u, float v,
        float nx, float ny, float nz
    ) {
        baker.addVertex(x, y, z)
            .setColor(255, 255, 255, 255)
            .setUv(u, v)
            .setUv2(240, 240) // LightTexture.FULL_BRIGHT
            .setNormal(nx, ny, nz);
    }
}
