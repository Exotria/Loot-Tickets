package com.leclowndu93150.loottickets.client;

import com.leclowndu93150.loottickets.LootTickets;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * Renders the 3D wooden sandwich-board billboard ("I KILLED A CAT") on the player's front and back
 * with shoulder straps whenever wearing CatShameBillboardItem in the chestplate slot.
 */
@OnlyIn(Dist.CLIENT)
public final class CatBillboardRenderer {

    private static final ResourceLocation TEXTURE =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "textures/entity/cat_shame_billboard.png");

    // 64x32 texture atlas:
    // Front/back billboard sign face: (0..48, 0..32) -> u: 0.0..0.75, v: 0.0..1.0
    // Wood border / strap strips:     (48..64, 0..32) -> u: 0.75..1.0, v: 0.0..1.0
    private static final float SIGN_U0 = 0.0F;
    private static final float SIGN_U1 = 0.75F;
    private static final float WOOD_U0 = 0.75F;
    private static final float WOOD_U1 = 1.0F;

    private CatBillboardRenderer() {}

    public static void renderOnTorso(
        HumanoidModel<?> humanoidModel,
        PoseStack poseStack,
        MultiBufferSource bufferSource,
        int packedLight
    ) {
        poseStack.pushPose();
        humanoidModel.body.translateAndRotate(poseStack);
        // Body coordinates: X in -4..4, Y in 0..12, Z in -2..2 (16 units = 1 block)
        poseStack.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);

        VertexConsumer vc = bufferSource.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        PoseStack.Pose pose = poseStack.last();

        // Front billboard panel (slightly wider than torso for comedic sandwich-board silhouette)
        drawBoard(vc, pose, -6.5F, 1.2F, -3.55F, 6.5F, 11.4F, -2.75F, packedLight, true);

        // Back billboard panel
        drawBoard(vc, pose, -6.5F, 1.2F, 2.75F, 6.5F, 11.4F, 3.55F, packedLight, false);

        // Left & right shoulder straps connecting front and back boards over the shoulders
        drawWoodBox(vc, pose, -3.5F, -0.45F, -3.2F, -1.9F, 1.3F, 3.2F, packedLight);
        drawWoodBox(vc, pose, 1.9F, -0.45F, -3.2F, 3.5F, 1.3F, 3.2F, packedLight);

        poseStack.popPose();
    }

    private static void drawBoard(
        VertexConsumer vc, PoseStack.Pose pose,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        int light, boolean isFront
    ) {
        // Outward-facing sign graphic (facing -Z for front board, +Z for back board)
        if (isFront) {
            // Front face (-Z) reads left-to-right when viewed from in front of player (-Z looking +Z)
            v(vc, pose, x0, y0, z0, SIGN_U0, 0.0F, 0, 0, -1, light);
            v(vc, pose, x0, y1, z0, SIGN_U0, 1.0F, 0, 0, -1, light);
            v(vc, pose, x1, y1, z0, SIGN_U1, 1.0F, 0, 0, -1, light);
            v(vc, pose, x1, y0, z0, SIGN_U1, 0.0F, 0, 0, -1, light);

            // Inner back of front board (+Z) plain wood
            v(vc, pose, x0, y0, z1, WOOD_U0, 0.0F, 0, 0, 1, light);
            v(vc, pose, x0, y1, z1, WOOD_U0, 1.0F, 0, 0, 1, light);
            v(vc, pose, x1, y1, z1, WOOD_U1, 1.0F, 0, 0, 1, light);
            v(vc, pose, x1, y0, z1, WOOD_U1, 0.0F, 0, 0, 1, light);
        } else {
            // Back face (+Z) reads left-to-right when viewed from behind player (+Z looking -Z)
            v(vc, pose, x1, y0, z1, SIGN_U0, 0.0F, 0, 0, 1, light);
            v(vc, pose, x1, y1, z1, SIGN_U0, 1.0F, 0, 0, 1, light);
            v(vc, pose, x0, y1, z1, SIGN_U1, 1.0F, 0, 0, 1, light);
            v(vc, pose, x0, y0, z1, SIGN_U1, 0.0F, 0, 0, 1, light);

            // Inner front of back board (-Z) plain wood
            v(vc, pose, x1, y0, z0, WOOD_U0, 0.0F, 0, 0, -1, light);
            v(vc, pose, x1, y1, z0, WOOD_U0, 1.0F, 0, 0, -1, light);
            v(vc, pose, x0, y1, z0, WOOD_U1, 1.0F, 0, 0, -1, light);
            v(vc, pose, x0, y0, z0, WOOD_U1, 0.0F, 0, 0, -1, light);
        }

        // Wooden thickness edges (top, bottom, left, right)
        drawEdgeFaces(vc, pose, x0, y0, z0, x1, y1, z1, light);
    }

    private static void drawWoodBox(
        VertexConsumer vc, PoseStack.Pose pose,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        int light
    ) {
        v(vc, pose, x1, y0, z0, WOOD_U0, 0.0F, 0, 0, -1, light);
        v(vc, pose, x1, y1, z0, WOOD_U0, 1.0F, 0, 0, -1, light);
        v(vc, pose, x0, y1, z0, WOOD_U1, 1.0F, 0, 0, -1, light);
        v(vc, pose, x0, y0, z0, WOOD_U1, 0.0F, 0, 0, -1, light);

        v(vc, pose, x0, y0, z1, WOOD_U0, 0.0F, 0, 0, 1, light);
        v(vc, pose, x0, y1, z1, WOOD_U0, 1.0F, 0, 0, 1, light);
        v(vc, pose, x1, y1, z1, WOOD_U1, 1.0F, 0, 0, 1, light);
        v(vc, pose, x1, y0, z1, WOOD_U1, 0.0F, 0, 0, 1, light);

        drawEdgeFaces(vc, pose, x0, y0, z0, x1, y1, z1, light);
    }

    private static void drawEdgeFaces(
        VertexConsumer vc, PoseStack.Pose pose,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        int light
    ) {
        // Left (-X)
        v(vc, pose, x0, y0, z0, WOOD_U0, 0.0F, -1, 0, 0, light);
        v(vc, pose, x0, y1, z0, WOOD_U0, 1.0F, -1, 0, 0, light);
        v(vc, pose, x0, y1, z1, WOOD_U1, 1.0F, -1, 0, 0, light);
        v(vc, pose, x0, y0, z1, WOOD_U1, 0.0F, -1, 0, 0, light);

        // Right (+X)
        v(vc, pose, x1, y0, z1, WOOD_U0, 0.0F, 1, 0, 0, light);
        v(vc, pose, x1, y1, z1, WOOD_U0, 1.0F, 1, 0, 0, light);
        v(vc, pose, x1, y1, z0, WOOD_U1, 1.0F, 1, 0, 0, light);
        v(vc, pose, x1, y0, z0, WOOD_U1, 0.0F, 1, 0, 0, light);

        // Top (-Y)
        v(vc, pose, x0, y0, z0, WOOD_U0, 0.0F, 0, -1, 0, light);
        v(vc, pose, x0, y0, z1, WOOD_U0, 1.0F, 0, -1, 0, light);
        v(vc, pose, x1, y0, z1, WOOD_U1, 1.0F, 0, -1, 0, light);
        v(vc, pose, x1, y0, z0, WOOD_U1, 0.0F, 0, -1, 0, light);

        // Bottom (+Y)
        v(vc, pose, x0, y1, z1, WOOD_U0, 0.0F, 0, 1, 0, light);
        v(vc, pose, x0, y1, z0, WOOD_U0, 1.0F, 0, 1, 0, light);
        v(vc, pose, x1, y1, z0, WOOD_U1, 1.0F, 0, 1, 0, light);
        v(vc, pose, x1, y1, z1, WOOD_U1, 0.0F, 0, 1, 0, light);
    }

    private static void v(
        VertexConsumer vc, PoseStack.Pose pose,
        float x, float y, float z,
        float u, float v,
        float nx, float ny, float nz,
        int light
    ) {
        vc.addVertex(pose, x, y, z)
            .setColor(255, 255, 255, 255)
            .setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light)
            .setNormal(pose, nx, ny, nz);
    }
}
