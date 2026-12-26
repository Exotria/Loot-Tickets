package com.leclowndu93150.loottickets.client;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.entity.FriendermanEntity;
import com.leclowndu93150.loottickets.registry.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * Renders Frienderman as a friendly tall Enderman with glowing purple eyes, a colorful silly
 * striped party hat with a spinning golden propeller, and the Frienderman Courier Box held in
 * his arms once picked up.
 */
@OnlyIn(Dist.CLIENT)
public class FriendermanRenderer extends EntityRenderer<FriendermanEntity> {

    private static final ResourceLocation TEXTURE =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "textures/entity/frienderman.png");

    public FriendermanRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.45F;
    }

    @Override
    public void render(
        FriendermanEntity entity,
        float entityYaw,
        float partialTick,
        PoseStack poseStack,
        MultiBufferSource bufferSource,
        int packedLight
    ) {
        float t = entity.tickCount + partialTick;
        float bob = (float) Math.sin(t * 0.22F) * 0.04F;
        boolean carrying = entity.isCarryingBox();

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - entityYaw));
        poseStack.translate(0.0, bob, 0.0);

        VertexConsumer vc = bufferSource.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));

        // UV palette regions on 32x32 frienderman.png:
        // (0..8, 0..8)   = dark enderman body
        // (8..16, 0..8)  = friendly enderman face with bright lavender eyes & smile
        // (16..24, 0..8) = colorful party hat stripes (cyan/magenta/gold)
        // (24..32, 0..8) = golden propeller blade
        // Legs (2 slender Enderman legs, height 1.55 blocks)
        drawBox(poseStack, vc, -0.18F, 0.0F, -0.06F, -0.06F, 1.55F, 0.06F, 0.0F, 0.0F, 0.25F, 0.25F, packedLight);
        drawBox(poseStack, vc, 0.06F, 0.0F, -0.06F, 0.18F, 1.55F, 0.06F, 0.0F, 0.0F, 0.25F, 0.25F, packedLight);

        // Torso
        drawBox(poseStack, vc, -0.24F, 1.55F, -0.13F, 0.24F, 2.30F, 0.13F, 0.0F, 0.0F, 0.25F, 0.25F, packedLight);

        // Head (friendly smiling face on -Z front)
        poseStack.pushPose();
        poseStack.translate(0.0, 2.30, 0.0);
        float headTilt = (float) Math.sin(t * 0.18F) * 5.0F;
        poseStack.mulPose(Axis.ZP.rotationDegrees(headTilt));
        drawHead(poseStack, vc, -0.25F, 0.0F, -0.25F, 0.25F, 0.50F, 0.25F, packedLight);

        // Silly colorful party hat brim + tall striped cone/crown
        drawBox(poseStack, vc, -0.34F, 0.50F, -0.34F, 0.34F, 0.56F, 0.34F, 0.50F, 0.0F, 0.75F, 0.25F, LightTexture.FULL_BRIGHT);
        drawBox(poseStack, vc, -0.22F, 0.56F, -0.22F, 0.22F, 0.88F, 0.22F, 0.50F, 0.0F, 0.75F, 0.25F, LightTexture.FULL_BRIGHT);
        drawBox(poseStack, vc, -0.12F, 0.88F, -0.12F, 0.12F, 1.05F, 0.12F, 0.50F, 0.0F, 0.75F, 0.25F, LightTexture.FULL_BRIGHT);

        // Spinning golden propeller on top of the silly hat!
        poseStack.pushPose();
        poseStack.translate(0.0, 1.08, 0.0);
        poseStack.mulPose(Axis.YP.rotationDegrees(t * 28.0F));
        drawBox(poseStack, vc, -0.28F, 0.0F, -0.04F, 0.28F, 0.04F, 0.04F, 0.75F, 0.0F, 1.0F, 0.25F, LightTexture.FULL_BRIGHT);
        drawBox(poseStack, vc, -0.04F, 0.0F, -0.28F, 0.04F, 0.04F, 0.28F, 0.75F, 0.0F, 1.0F, 0.25F, LightTexture.FULL_BRIGHT);
        poseStack.popPose();
        poseStack.popPose();

        // Arms (raised forward when carrying the courier box, otherwise cheerful wave)
        float armPitch = carrying ? 55.0F : (float) Math.sin(t * 0.25F) * 14.0F;
        poseStack.pushPose();
        poseStack.translate(-0.30, 2.22, 0.0);
        poseStack.mulPose(Axis.XP.rotationDegrees(armPitch));
        drawBox(poseStack, vc, -0.06F, -1.25F, -0.06F, 0.06F, 0.0F, 0.06F, 0.0F, 0.0F, 0.25F, 0.25F, packedLight);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.translate(0.30, 2.22, 0.0);
        poseStack.mulPose(Axis.XP.rotationDegrees(carrying ? 55.0F : -armPitch));
        drawBox(poseStack, vc, -0.06F, -1.25F, -0.06F, 0.06F, 0.0F, 0.06F, 0.0F, 0.0F, 0.25F, 0.25F, packedLight);
        poseStack.popPose();

        // Held Frienderman Courier Box
        if (carrying) {
            poseStack.pushPose();
            poseStack.translate(-0.28, 1.45, -0.82);
            poseStack.scale(0.56F, 0.56F, 0.56F);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                ModBlocks.FRIENDERMAN_BOX.get().defaultBlockState(),
                poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY
            );
            poseStack.popPose();
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private void drawHead(
        PoseStack poseStack, VertexConsumer vc,
        float x0, float y0, float z0, float x1, float y1, float z1,
        int light
    ) {
        PoseStack.Pose pose = poseStack.last();
        // Front face (-Z): glowing friendly eyes & smile
        quad(vc, pose, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, 0.25F, 0.0F, 0.50F, 0.25F, 0, 0, -1, LightTexture.FULL_BRIGHT);
        // Back, sides, top, bottom: dark Enderman skin
        quad(vc, pose, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, 0.0F, 0.0F, 0.25F, 0.25F, 0, 0, 1, light);
        quad(vc, pose, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, 0.0F, 0.0F, 0.25F, 0.25F, -1, 0, 0, light);
        quad(vc, pose, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, 0.0F, 0.0F, 0.25F, 0.25F, 1, 0, 0, light);
        quad(vc, pose, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0.0F, 0.0F, 0.25F, 0.25F, 0, 1, 0, light);
        quad(vc, pose, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0.0F, 0.0F, 0.25F, 0.25F, 0, -1, 0, light);
    }

    private void drawBox(
        PoseStack poseStack, VertexConsumer vc,
        float x0, float y0, float z0, float x1, float y1, float z1,
        float u0, float v0, float u1, float v1,
        int light
    ) {
        PoseStack.Pose pose = poseStack.last();
        quad(vc, pose, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, u0, v0, u1, v1, 0, 0, -1, light);
        quad(vc, pose, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, u0, v0, u1, v1, 0, 0, 1, light);
        quad(vc, pose, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, u0, v0, u1, v1, -1, 0, 0, light);
        quad(vc, pose, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, u0, v0, u1, v1, 1, 0, 0, light);
        quad(vc, pose, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, u0, v0, u1, v1, 0, 1, 0, light);
        quad(vc, pose, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, u0, v0, u1, v1, 0, -1, 0, light);
    }

    private void quad(
        VertexConsumer vc, PoseStack.Pose pose,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        float x2, float y2, float z2,
        float x3, float y3, float z3,
        float u0, float v0, float u1, float v1,
        float nx, float ny, float nz, int light
    ) {
        vc.addVertex(pose, x0, y0, z0).setColor(255, 255, 255, 255).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x1, y1, z1).setColor(255, 255, 255, 255).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x2, y2, z2).setColor(255, 255, 255, 255).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x3, y3, z3).setColor(255, 255, 255, 255).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    @Override
    public ResourceLocation getTextureLocation(FriendermanEntity entity) {
        return TEXTURE;
    }
}
