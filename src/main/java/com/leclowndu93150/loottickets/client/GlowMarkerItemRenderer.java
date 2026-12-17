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
 * Dynamic 128x128 item renderer for the slim Brass Torch-Stylus Glow Marker.
 * Renders the mahogany & brass casing, tints the glowing nib & ink ring with the active
 * vanilla dye color (fullbright!), and displays the active symbol (or a bold serif 'T'
 * when in text-only mode) right inside the beveled brass plaque in inventory, hotbar, and hand.
 */
public class GlowMarkerItemRenderer extends BlockEntityWithoutLevelRenderer {

    private static final ResourceLocation BASE_TEXTURE =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "textures/item/glow_marker_base.png");
    private static final ResourceLocation GLOW_TEXTURE =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "textures/item/glow_marker_glow.png");
    private static final ResourceLocation TEXT_BADGE_TEXTURE =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "textures/misc/glow_marker_text_badge.png");

    // Display plaque icon window in normalized [0..1] UV coordinates on the 128x128 marker texture
    // (Matches x=55..73, y=58..76 in top-down pixel coordinates -> y_gl = 1 - y/128)
    private static final float BADGE_X0 = 55.0F / 128.0F;
    private static final float BADGE_X1 = 73.0F / 128.0F;
    private static final float BADGE_Y0 = 1.0F - (76.0F / 128.0F);
    private static final float BADGE_Y1 = 1.0F - (58.0F / 128.0F);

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

        boolean flatGui = (displayContext == ItemDisplayContext.GUI);
        float frontZ = flatGui ? 0.5F : 0.532F;
        float backZ = 0.468F;
        int baseLight = flatGui ? LightTexture.FULL_BRIGHT : packedLight;

        poseStack.pushPose();
        Matrix4f mat = poseStack.last().pose();
        PoseStack.Pose pose = poseStack.last();

        // 1. Base mahogany & brass case (front, and back when held/in-world)
        VertexConsumer baseConsumer = buffer.getBuffer(RenderType.entityCutoutNoCull(BASE_TEXTURE));
        emitFrontQuad(baseConsumer, mat, pose, 0.0F, 0.0F, 1.0F, 1.0F, frontZ, 0.0F, 0.0F, 1.0F, 1.0F, 255, 255, 255, 255, baseLight, packedOverlay);
        if (!flatGui) {
            emitBackQuad(baseConsumer, mat, pose, 0.0F, 0.0F, 1.0F, 1.0F, backZ, 0.0F, 0.0F, 1.0F, 1.0F, 255, 255, 255, 255, baseLight, packedOverlay);
            // Slim brass/mahogany thickness strip along the two vertical barrel sides for 3D solidity in hand!
            emitSideThickness(baseConsumer, mat, pose, frontZ, backZ, baseLight, packedOverlay);
        }

        // 2. Dyed fullbright glow layer (nib, indicator dot, ink ring, sparkles)
        VertexConsumer glowConsumer = buffer.getBuffer(RenderType.entityTranslucent(GLOW_TEXTURE));
        emitFrontQuad(glowConsumer, mat, pose, 0.0F, 0.0F, 1.0F, 1.0F, frontZ + 0.002F, 0.0F, 0.0F, 1.0F, 1.0F, r, g, b, 255, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        if (!flatGui) {
            emitBackQuad(glowConsumer, mat, pose, 0.0F, 0.0F, 1.0F, 1.0F, backZ - 0.002F, 0.0F, 0.0F, 1.0F, 1.0F, r, g, b, 255, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        }

        // 3. Live mini symbol preview (Symbols mode) or bold serif 'T' (Text mode) inside the beveled brass plaque!
        if (!data.isTextMode()) {
            GlowMarkerSymbol sym = data.getSymbol();
            VertexConsumer symConsumer = buffer.getBuffer(RenderType.entityTranslucent(GlowMarkerScreen.SYMBOL_ATLAS));
            emitFrontQuad(symConsumer, mat, pose, BADGE_X0, BADGE_Y0, BADGE_X1, BADGE_Y1, frontZ + 0.004F,
                sym.getU0(), sym.getV0(), sym.getU1(), sym.getV1(), r, g, b, 255, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            if (!flatGui) {
                emitBackQuad(symConsumer, mat, pose, BADGE_X0, BADGE_Y0, BADGE_X1, BADGE_Y1, backZ - 0.004F,
                    sym.getU0(), sym.getV0(), sym.getU1(), sym.getV1(), r, g, b, 255, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            }
        } else {
            VertexConsumer textBadgeConsumer = buffer.getBuffer(RenderType.entityTranslucent(TEXT_BADGE_TEXTURE));
            emitFrontQuad(textBadgeConsumer, mat, pose, BADGE_X0, BADGE_Y0, BADGE_X1, BADGE_Y1, frontZ + 0.004F,
                0.0F, 0.0F, 1.0F, 1.0F, r, g, b, 255, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            if (!flatGui) {
                emitBackQuad(textBadgeConsumer, mat, pose, BADGE_X0, BADGE_Y0, BADGE_X1, BADGE_Y1, backZ - 0.004F,
                    0.0F, 0.0F, 1.0F, 1.0F, r, g, b, 255, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            }
        }

        poseStack.popPose();
    }

    private static void emitSideThickness(
        VertexConsumer consumer,
        Matrix4f mat,
        PoseStack.Pose pose,
        float frontZ,
        float backZ,
        int light,
        int overlay
    ) {
        // Slim vertical barrel side faces (x = 48/128 and x = 80/128, y = 18/128..90/128) sampling dark mahogany UV
        float lx = 48.0F / 128.0F;
        float rx = 80.0F / 128.0F;
        float y0 = 1.0F - (110.0F / 128.0F);
        float y1 = 1.0F - (38.0F / 128.0F);
        float u = 52.0F / 128.0F;
        float v0 = 42.0F / 128.0F;
        float v1 = 100.0F / 128.0F;

        // Left side
        consumer.addVertex(mat, lx, y1, backZ).setColor(200, 200, 200, 255).setUv(u, v0).setOverlay(overlay).setLight(light).setNormal(pose, -1, 0, 0);
        consumer.addVertex(mat, lx, y0, backZ).setColor(200, 200, 200, 255).setUv(u, v1).setOverlay(overlay).setLight(light).setNormal(pose, -1, 0, 0);
        consumer.addVertex(mat, lx, y0, frontZ).setColor(200, 200, 200, 255).setUv(u, v1).setOverlay(overlay).setLight(light).setNormal(pose, -1, 0, 0);
        consumer.addVertex(mat, lx, y1, frontZ).setColor(200, 200, 200, 255).setUv(u, v0).setOverlay(overlay).setLight(light).setNormal(pose, -1, 0, 0);

        // Right side
        consumer.addVertex(mat, rx, y1, frontZ).setColor(180, 180, 180, 255).setUv(u, v0).setOverlay(overlay).setLight(light).setNormal(pose, 1, 0, 0);
        consumer.addVertex(mat, rx, y0, frontZ).setColor(180, 180, 180, 255).setUv(u, v1).setOverlay(overlay).setLight(light).setNormal(pose, 1, 0, 0);
        consumer.addVertex(mat, rx, y0, backZ).setColor(180, 180, 180, 255).setUv(u, v1).setOverlay(overlay).setLight(light).setNormal(pose, 1, 0, 0);
        consumer.addVertex(mat, rx, y1, backZ).setColor(180, 180, 180, 255).setUv(u, v0).setOverlay(overlay).setLight(light).setNormal(pose, 1, 0, 0);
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
