package com.leclowndu93150.loottickets.client;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.component.GlowMarkerData;
import com.leclowndu93150.loottickets.component.GlowMarkerSymbol;
import com.leclowndu93150.loottickets.item.GlowMarkerItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

/**
 * Dynamic item renderer for the Brass & Mahogany Glow Marker:
 *  - In GUI & Item Frames: renders the crisp 128x128 2D stylus sprite with dyed fullbright glow & live plaque icon.
 *  - In Hand & World (3D): renders a solid 3D Brass & Mahogany stylus prism with a single tapered fullbright
 *    glowing nib, glowing dyed ink ring, and front/back brass display plaques (zero double-layering or Z-fighting).
 */
public class GlowMarkerItemRenderer extends BlockEntityWithoutLevelRenderer {

    private static final ResourceLocation BASE_TEXTURE =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "textures/item/glow_marker_base.png");
    private static final ResourceLocation GLOW_TEXTURE =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "textures/item/glow_marker_glow.png");
    private static final ResourceLocation TEXT_BADGE_TEXTURE =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "textures/misc/glow_marker_text_badge.png");

    // 2D GUI display plaque icon window in normalized [0..1] coordinates on the 128x128 texture
    private static final float GUI_BADGE_X0 = 55.0F / 128.0F;
    private static final float GUI_BADGE_X1 = 73.0F / 128.0F;
    private static final float GUI_BADGE_Y0 = 1.0F - (76.0F / 128.0F);
    private static final float GUI_BADGE_Y1 = 1.0F - (58.0F / 128.0F);

    // Verified opaque texture regions sampled from glow_marker_base.png for the 3D stylus materials
    private static final float BRASS_U0 = 54.0F / 128.0F, BRASS_U1 = 74.0F / 128.0F;
    private static final float BRASS_V0 = 107.0F / 128.0F, BRASS_V1 = 110.0F / 128.0F;

    private static final float WOOD_U0 = 54.0F / 128.0F, WOOD_U1 = 74.0F / 128.0F;
    private static final float WOOD_V0 = 88.0F / 128.0F, WOOD_V1 = 102.0F / 128.0F;

    private static final float SLATE_U0 = 57.0F / 128.0F, SLATE_U1 = 71.0F / 128.0F;
    private static final float SLATE_V0 = 59.0F / 128.0F, SLATE_V1 = 73.0F / 128.0F;

    // Guaranteed solid opaque white (255,255,255,255) texel on glow_marker_text_badge.png for dyed fullbright nib/ring
    private static final float WHITE_U = 2.5F / 16.0F;
    private static final float WHITE_V = 1.5F / 16.0F;

    public GlowMarkerItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(
        ItemStack stack,
        ItemDisplayContext displayContext,
        PoseStack poseStack,
        MultiBufferSource buffer,
        int packedLight,
        int packedOverlay
    ) {
        GlowMarkerData data = GlowMarkerItem.getData(stack);
        int rgb = data.getGlowRgb();
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;

        poseStack.pushPose();
        Matrix4f mat = poseStack.last().pose();
        PoseStack.Pose pose = poseStack.last();

        if (displayContext == ItemDisplayContext.GUI || displayContext == ItemDisplayContext.FIXED) {
            renderFlat2D(buffer, mat, pose, data, r, g, b,
                displayContext == ItemDisplayContext.GUI ? LightTexture.FULL_BRIGHT : packedLight,
                packedOverlay);
        } else {
            renderSolid3DStylus(buffer, mat, pose, data, r, g, b, packedLight, packedOverlay);
        }

        poseStack.popPose();
    }

    private static void renderFlat2D(
        MultiBufferSource buffer,
        Matrix4f mat,
        PoseStack.Pose pose,
        GlowMarkerData data,
        int r, int g, int b,
        int light,
        int overlay
    ) {
        float z = 0.5F;
        VertexConsumer baseConsumer = buffer.getBuffer(RenderType.entityCutoutNoCull(BASE_TEXTURE));
        emitFrontQuad(baseConsumer, mat, pose, 0.0F, 0.0F, 1.0F, 1.0F, z, 0.0F, 0.0F, 1.0F, 1.0F, 255, 255, 255, 255, light, overlay);

        VertexConsumer glowConsumer = buffer.getBuffer(RenderType.entityTranslucent(GLOW_TEXTURE));
        emitFrontQuad(glowConsumer, mat, pose, 0.0F, 0.0F, 1.0F, 1.0F, z + 0.002F, 0.0F, 0.0F, 1.0F, 1.0F, r, g, b, 255, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);

        emitPlaqueBadge(buffer, mat, pose, data, GUI_BADGE_X0, GUI_BADGE_Y0, GUI_BADGE_X1, GUI_BADGE_Y1, z + 0.004F, true, r, g, b);
    }

    private static void renderSolid3DStylus(
        MultiBufferSource buffer,
        Matrix4f mat,
        PoseStack.Pose pose,
        GlowMarkerData data,
        int r, int g, int b,
        int light,
        int overlay
    ) {
        VertexConsumer solid = buffer.getBuffer(RenderType.entitySolid(BASE_TEXTURE));

        // 1. Bottom brass pommel & ferrule (solid 3D boxes centered at x=0.5, z=0.5)
        emitBox(solid, mat, pose, 0.43F, 0.06F, 0.43F, 0.57F, 0.13F, 0.57F, BRASS_U0, BRASS_V0, BRASS_U1, BRASS_V1, light, overlay);
        emitBox(solid, mat, pose, 0.395F, 0.13F, 0.395F, 0.605F, 0.195F, 0.605F, BRASS_U0, BRASS_V0, BRASS_U1, BRASS_V1, light, overlay);

        // 2. Main dark mahogany shaft
        emitBox(solid, mat, pose, 0.405F, 0.195F, 0.405F, 0.595F, 0.675F, 0.595F, WOOD_U0, WOOD_V0, WOOD_U1, WOOD_V1, light, overlay);

        // 3. Upper brass collar (lowered so the glowing nib pyramid meets close to the collar edge)
        emitBox(solid, mat, pose, 0.395F, 0.675F, 0.395F, 0.605F, 0.735F, 0.605F, BRASS_U0, BRASS_V0, BRASS_U1, BRASS_V1, light, overlay);

        // 4. Front (+Z) & Back (-Z) beveled brass plaque frames with recessed dark slate backing (strictly non-coplanar!)
        emitBox(solid, mat, pose, 0.415F, 0.32F, 0.595F, 0.585F, 0.54F, 0.605F, BRASS_U0, BRASS_V0, BRASS_U1, BRASS_V1, light, overlay);
        emitBox(solid, mat, pose, 0.415F, 0.32F, 0.395F, 0.585F, 0.54F, 0.405F, BRASS_U0, BRASS_V0, BRASS_U1, BRASS_V1, light, overlay);

        emitFrontQuad(solid, mat, pose, 0.428F, 0.335F, 0.572F, 0.525F, 0.608F, SLATE_U0, SLATE_V0, SLATE_U1, SLATE_V1, 255, 255, 255, 255, light, overlay);
        emitBackQuad(solid, mat, pose, 0.428F, 0.335F, 0.572F, 0.525F, 0.392F, SLATE_U0, SLATE_V0, SLATE_U1, SLATE_V1, 255, 255, 255, 255, light, overlay);

        // 5. Fullbright dyed glowing ink ring & single tapered 4-sided glowing nib pyramid
        VertexConsumer glow = buffer.getBuffer(RenderType.entitySolid(TEXT_BADGE_TEXTURE));
        emitTintedBox(glow, mat, pose, 0.399F, 0.585F, 0.399F, 0.601F, 0.625F, 0.601F, WHITE_U, WHITE_V, r, g, b, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        emitTaperedNib(glow, mat, pose, 0.5F, 0.735F, 0.96F, 0.093F, 0.014F, WHITE_U, WHITE_V, r, g, b);

        // 6. Live glowing active symbol (or bold serif 'T') mounted cleanly 0.004 proud of front & back slate plaques
        emitPlaqueBadge(buffer, mat, pose, data, 0.436F, 0.366F, 0.564F, 0.494F, 0.612F, true, r, g, b);
        emitPlaqueBadge(buffer, mat, pose, data, 0.436F, 0.366F, 0.564F, 0.494F, 0.388F, false, r, g, b);
    }

    private static void emitPlaqueBadge(
        MultiBufferSource buffer,
        Matrix4f mat,
        PoseStack.Pose pose,
        GlowMarkerData data,
        float x0, float y0, float x1, float y1, float z,
        boolean front,
        int r, int g, int b
    ) {
        if (!data.isTextMode()) {
            GlowMarkerSymbol sym = data.getSymbol();
            VertexConsumer symConsumer = buffer.getBuffer(RenderType.entityCutoutNoCull(GlowMarkerScreen.SYMBOL_ATLAS));
            if (front) {
                emitFrontQuad(symConsumer, mat, pose, x0, y0, x1, y1, z,
                    sym.getU0(), sym.getV0(), sym.getU1(), sym.getV1(), r, g, b, 255, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            } else {
                emitBackQuad(symConsumer, mat, pose, x0, y0, x1, y1, z,
                    sym.getU0(), sym.getV0(), sym.getU1(), sym.getV1(), r, g, b, 255, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            }
        } else {
            VertexConsumer textBadgeConsumer = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXT_BADGE_TEXTURE));
            if (front) {
                emitFrontQuad(textBadgeConsumer, mat, pose, x0, y0, x1, y1, z,
                    0.0F, 0.0F, 1.0F, 1.0F, r, g, b, 255, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            } else {
                emitBackQuad(textBadgeConsumer, mat, pose, x0, y0, x1, y1, z,
                    0.0F, 0.0F, 1.0F, 1.0F, r, g, b, 255, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            }
        }
    }

    private static void emitBox(
        VertexConsumer c, Matrix4f mat, PoseStack.Pose pose,
        float x0, float y0, float z0, float x1, float y1, float z1,
        float u0, float v0, float u1, float v1,
        int light, int overlay
    ) {
        // Front (+Z)
        emitFrontQuad(c, mat, pose, x0, y0, x1, y1, z1, u0, v0, u1, v1, 255, 255, 255, 255, light, overlay);
        // Back (-Z)
        emitBackQuad(c, mat, pose, x0, y0, x1, y1, z0, u0, v0, u1, v1, 235, 235, 235, 255, light, overlay);
        // Left (-X)
        c.addVertex(mat, x0, y1, z0).setColor(215, 215, 215, 255).setUv(u0, v0).setOverlay(overlay).setLight(light).setNormal(pose, -1, 0, 0);
        c.addVertex(mat, x0, y0, z0).setColor(215, 215, 215, 255).setUv(u0, v1).setOverlay(overlay).setLight(light).setNormal(pose, -1, 0, 0);
        c.addVertex(mat, x0, y0, z1).setColor(215, 215, 215, 255).setUv(u1, v1).setOverlay(overlay).setLight(light).setNormal(pose, -1, 0, 0);
        c.addVertex(mat, x0, y1, z1).setColor(215, 215, 215, 255).setUv(u1, v0).setOverlay(overlay).setLight(light).setNormal(pose, -1, 0, 0);
        // Right (+X)
        c.addVertex(mat, x1, y1, z1).setColor(215, 215, 215, 255).setUv(u0, v0).setOverlay(overlay).setLight(light).setNormal(pose, 1, 0, 0);
        c.addVertex(mat, x1, y0, z1).setColor(215, 215, 215, 255).setUv(u0, v1).setOverlay(overlay).setLight(light).setNormal(pose, 1, 0, 0);
        c.addVertex(mat, x1, y0, z0).setColor(215, 215, 215, 255).setUv(u1, v1).setOverlay(overlay).setLight(light).setNormal(pose, 1, 0, 0);
        c.addVertex(mat, x1, y1, z0).setColor(215, 215, 215, 255).setUv(u1, v0).setOverlay(overlay).setLight(light).setNormal(pose, 1, 0, 0);
        // Top (+Y)
        c.addVertex(mat, x0, y1, z0).setColor(255, 255, 255, 255).setUv(u0, v0).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
        c.addVertex(mat, x0, y1, z1).setColor(255, 255, 255, 255).setUv(u0, v1).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
        c.addVertex(mat, x1, y1, z1).setColor(255, 255, 255, 255).setUv(u1, v1).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
        c.addVertex(mat, x1, y1, z0).setColor(255, 255, 255, 255).setUv(u1, v0).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
        // Bottom (-Y)
        c.addVertex(mat, x0, y0, z1).setColor(185, 185, 185, 255).setUv(u0, v0).setOverlay(overlay).setLight(light).setNormal(pose, 0, -1, 0);
        c.addVertex(mat, x0, y0, z0).setColor(185, 185, 185, 255).setUv(u0, v1).setOverlay(overlay).setLight(light).setNormal(pose, 0, -1, 0);
        c.addVertex(mat, x1, y0, z0).setColor(185, 185, 185, 255).setUv(u1, v1).setOverlay(overlay).setLight(light).setNormal(pose, 0, -1, 0);
        c.addVertex(mat, x1, y0, z1).setColor(185, 185, 185, 255).setUv(u1, v0).setOverlay(overlay).setLight(light).setNormal(pose, 0, -1, 0);
    }

    private static void emitTintedBox(
        VertexConsumer c, Matrix4f mat, PoseStack.Pose pose,
        float x0, float y0, float z0, float x1, float y1, float z1,
        float u, float v,
        int r, int g, int b, int light, int overlay
    ) {
        int sr = (int) (r * 0.88F), sg = (int) (g * 0.88F), sb = (int) (b * 0.88F);
        emitFrontQuad(c, mat, pose, x0, y0, x1, y1, z1, u, v, u, v, r, g, b, 255, light, overlay);
        emitBackQuad(c, mat, pose, x0, y0, x1, y1, z0, u, v, u, v, r, g, b, 255, light, overlay);
        c.addVertex(mat, x0, y1, z0).setColor(sr, sg, sb, 255).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose, -1, 0, 0);
        c.addVertex(mat, x0, y0, z0).setColor(sr, sg, sb, 255).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose, -1, 0, 0);
        c.addVertex(mat, x0, y0, z1).setColor(sr, sg, sb, 255).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose, -1, 0, 0);
        c.addVertex(mat, x0, y1, z1).setColor(sr, sg, sb, 255).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose, -1, 0, 0);
        c.addVertex(mat, x1, y1, z1).setColor(sr, sg, sb, 255).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose, 1, 0, 0);
        c.addVertex(mat, x1, y0, z1).setColor(sr, sg, sb, 255).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose, 1, 0, 0);
        c.addVertex(mat, x1, y0, z0).setColor(sr, sg, sb, 255).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose, 1, 0, 0);
        c.addVertex(mat, x1, y1, z0).setColor(sr, sg, sb, 255).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose, 1, 0, 0);
    }

    private static void emitTaperedNib(
        VertexConsumer c, Matrix4f mat, PoseStack.Pose pose,
        float cx, float yBot, float yTop, float rBot, float rTop,
        float u, float v, int r, int g, int b
    ) {
        int light = LightTexture.FULL_BRIGHT;
        int ov = OverlayTexture.NO_OVERLAY;
        int sr = (int) (r * 0.85F), sg = (int) (g * 0.85F), sb = (int) (b * 0.85F);
        int tr = Math.min(255, r + 40), tg = Math.min(255, g + 40), tb = Math.min(255, b + 40);

        float bx0 = cx - rBot, bx1 = cx + rBot, bz0 = cx - rBot, bz1 = cx + rBot;
        float tx0 = cx - rTop, tx1 = cx + rTop, tz0 = cx - rTop, tz1 = cx + rTop;

        // Front (+Z)
        c.addVertex(mat, tx0, yTop, tz1).setColor(tr, tg, tb, 255).setUv(u, v).setOverlay(ov).setLight(light).setNormal(pose, 0, 0.25F, 0.97F);
        c.addVertex(mat, bx0, yBot, bz1).setColor(r, g, b, 255).setUv(u, v).setOverlay(ov).setLight(light).setNormal(pose, 0, 0.25F, 0.97F);
        c.addVertex(mat, bx1, yBot, bz1).setColor(r, g, b, 255).setUv(u, v).setOverlay(ov).setLight(light).setNormal(pose, 0, 0.25F, 0.97F);
        c.addVertex(mat, tx1, yTop, tz1).setColor(tr, tg, tb, 255).setUv(u, v).setOverlay(ov).setLight(light).setNormal(pose, 0, 0.25F, 0.97F);

        // Back (-Z)
        c.addVertex(mat, tx1, yTop, tz0).setColor(tr, tg, tb, 255).setUv(u, v).setOverlay(ov).setLight(light).setNormal(pose, 0, 0.25F, -0.97F);
        c.addVertex(mat, bx1, yBot, bz0).setColor(r, g, b, 255).setUv(u, v).setOverlay(ov).setLight(light).setNormal(pose, 0, 0.25F, -0.97F);
        c.addVertex(mat, bx0, yBot, bz0).setColor(r, g, b, 255).setUv(u, v).setOverlay(ov).setLight(light).setNormal(pose, 0, 0.25F, -0.97F);
        c.addVertex(mat, tx0, yTop, tz0).setColor(tr, tg, tb, 255).setUv(u, v).setOverlay(ov).setLight(light).setNormal(pose, 0, 0.25F, -0.97F);

        // Left (-X)
        c.addVertex(mat, tx0, yTop, tz0).setColor(tr, tg, tb, 255).setUv(u, v).setOverlay(ov).setLight(light).setNormal(pose, -0.97F, 0.25F, 0);
        c.addVertex(mat, bx0, yBot, bz0).setColor(sr, sg, sb, 255).setUv(u, v).setOverlay(ov).setLight(light).setNormal(pose, -0.97F, 0.25F, 0);
        c.addVertex(mat, bx0, yBot, bz1).setColor(sr, sg, sb, 255).setUv(u, v).setOverlay(ov).setLight(light).setNormal(pose, -0.97F, 0.25F, 0);
        c.addVertex(mat, tx0, yTop, tz1).setColor(tr, tg, tb, 255).setUv(u, v).setOverlay(ov).setLight(light).setNormal(pose, -0.97F, 0.25F, 0);

        // Right (+X)
        c.addVertex(mat, tx1, yTop, tz1).setColor(tr, tg, tb, 255).setUv(u, v).setOverlay(ov).setLight(light).setNormal(pose, 0.97F, 0.25F, 0);
        c.addVertex(mat, bx1, yBot, bz1).setColor(sr, sg, sb, 255).setUv(u, v).setOverlay(ov).setLight(light).setNormal(pose, 0.97F, 0.25F, 0);
        c.addVertex(mat, bx1, yBot, bz0).setColor(sr, sg, sb, 255).setUv(u, v).setOverlay(ov).setLight(light).setNormal(pose, 0.97F, 0.25F, 0);
        c.addVertex(mat, tx1, yTop, tz0).setColor(tr, tg, tb, 255).setUv(u, v).setOverlay(ov).setLight(light).setNormal(pose, 0.97F, 0.25F, 0);

        // Bright nib tip cap (+Y)
        c.addVertex(mat, tx0, yTop, tz0).setColor(tr, tg, tb, 255).setUv(u, v).setOverlay(ov).setLight(light).setNormal(pose, 0, 1, 0);
        c.addVertex(mat, tx0, yTop, tz1).setColor(tr, tg, tb, 255).setUv(u, v).setOverlay(ov).setLight(light).setNormal(pose, 0, 1, 0);
        c.addVertex(mat, tx1, yTop, tz1).setColor(tr, tg, tb, 255).setUv(u, v).setOverlay(ov).setLight(light).setNormal(pose, 0, 1, 0);
        c.addVertex(mat, tx1, yTop, tz0).setColor(tr, tg, tb, 255).setUv(u, v).setOverlay(ov).setLight(light).setNormal(pose, 0, 1, 0);
    }

    private static void emitFrontQuad(
        VertexConsumer consumer, Matrix4f mat, PoseStack.Pose pose,
        float x0, float y0, float x1, float y1, float z,
        float u0, float v0, float u1, float v1,
        int r, int g, int b, int a, int light, int overlay
    ) {
        consumer.addVertex(mat, x0, y1, z).setColor(r, g, b, a).setUv(u0, v0).setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, 1);
        consumer.addVertex(mat, x0, y0, z).setColor(r, g, b, a).setUv(u0, v1).setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, 1);
        consumer.addVertex(mat, x1, y0, z).setColor(r, g, b, a).setUv(u1, v1).setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, 1);
        consumer.addVertex(mat, x1, y1, z).setColor(r, g, b, a).setUv(u1, v0).setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, 1);
    }

    private static void emitBackQuad(
        VertexConsumer consumer, Matrix4f mat, PoseStack.Pose pose,
        float x0, float y0, float x1, float y1, float z,
        float u0, float v0, float u1, float v1,
        int r, int g, int b, int a, int light, int overlay
    ) {
        // Mirror U horizontally so the back plaque icon reads properly when viewed from behind
        consumer.addVertex(mat, x1, y1, z).setColor(r, g, b, a).setUv(u0, v0).setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, -1);
        consumer.addVertex(mat, x1, y0, z).setColor(r, g, b, a).setUv(u0, v1).setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, -1);
        consumer.addVertex(mat, x0, y0, z).setColor(r, g, b, a).setUv(u1, v1).setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, -1);
        consumer.addVertex(mat, x0, y1, z).setColor(r, g, b, a).setUv(u1, v0).setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, -1);
    }
}
