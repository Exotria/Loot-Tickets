package com.leclowndu93150.loottickets.client;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.entity.SilklineSpiderEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.SpiderModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Renders the Silkline Spider as a miniature 3D spider (using SpiderModel) with glowing red eyes
 * and a live glistening 3D spider-silk strand trailing back to the block the player launched from.
 */
public class SilklineSpiderRenderer extends EntityRenderer<SilklineSpiderEntity> {

    private static final ResourceLocation SPIDER_TEXTURE =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "textures/entity/silkline_spider.png");
    private static final ResourceLocation SPIDER_EYES_TEXTURE =
        ResourceLocation.withDefaultNamespace("textures/entity/spider_eyes.png");

    private static final float SPIDER_SCALE = 0.34F;
    private static final int SILK_SEGMENTS = 16;

    private final SpiderModel<SilklineSpiderEntity> model;

    public SilklineSpiderRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new SpiderModel<>(context.bakeLayer(ModelLayers.SPIDER));
        this.shadowRadius = 0.18F;
    }

    @Override
    public boolean shouldRender(SilklineSpiderEntity entity, Frustum camera, double camX, double camY, double camZ) {
        // Always render when within tracking range so the 3D silk strand doesn't clip out when looking along the bridge
        return true;
    }

    @Override
    public void render(
        SilklineSpiderEntity entity,
        float entityYaw,
        float partialTicks,
        PoseStack poseStack,
        MultiBufferSource buffer,
        int packedLight
    ) {
        // 1. Render miniature 3D spider body + glowing eyes
        poseStack.pushPose();
        poseStack.translate(0.0, 0.14, 0.0);

        float yaw = Mth.lerp(partialTicks, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());
        poseStack.mulPose(Axis.YP.rotationDegrees(yaw + 180.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch * 0.45F));

        // Vanilla EntityModels are Y-inverted relative to world coordinates
        poseStack.scale(-SPIDER_SCALE, -SPIDER_SCALE, SPIDER_SCALE);
        poseStack.translate(0.0, -1.25, 0.0);

        float ageInTicks = entity.tickCount + partialTicks;
        float legSpeed = entity.isReturning() ? 2.4F : 1.5F;
        this.model.setupAnim(entity, ageInTicks * legSpeed, 0.95F, ageInTicks, 0.0F, 0.0F);

        VertexConsumer bodyConsumer = buffer.getBuffer(RenderType.entityCutoutNoCull(SPIDER_TEXTURE));
        this.model.renderToBuffer(poseStack, bodyConsumer, packedLight, OverlayTexture.NO_OVERLAY);

        VertexConsumer eyesConsumer = buffer.getBuffer(RenderType.eyes(SPIDER_EYES_TEXTURE));
        this.model.renderToBuffer(poseStack, eyesConsumer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);

        poseStack.popPose();

        // 2. Render glistening 3D spider-silk strand connecting spider to launch anchor block
        BlockPos anchorPos = entity.getAnchorPos();
        if (!anchorPos.equals(BlockPos.ZERO)) {
            renderSilkStrand(entity, anchorPos, partialTicks, poseStack, buffer);
        }

        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    private static void renderSilkStrand(
        SilklineSpiderEntity entity,
        BlockPos anchorPos,
        float partialTicks,
        PoseStack poseStack,
        MultiBufferSource buffer
    ) {
        double ex = Mth.lerp(partialTicks, entity.xo, entity.getX());
        double ey = Mth.lerp(partialTicks, entity.yo, entity.getY()) + 0.14;
        double ez = Mth.lerp(partialTicks, entity.zo, entity.getZ());

        Vec3 anchor = new Vec3(anchorPos.getX() + 0.5, anchorPos.getY() + 0.92, anchorPos.getZ() + 0.5);
        float dx = (float) (anchor.x - ex);
        float dy = (float) (anchor.y - ey);
        float dz = (float) (anchor.z - ez);

        float horizLenSq = dx * dx + dz * dz;
        float totalLenSq = horizLenSq + dy * dy;
        if (totalLenSq < 0.04F) {
            return;
        }

        // Crossed-ribbon offsets perpendicular to the strand direction (~0.022 blocks thick)
        float halfWidth = 0.022F;
        float invHoriz = horizLenSq > 1.0E-5F ? (float) (1.0 / Math.sqrt(horizLenSq)) : 0.0F;
        float perpX = horizLenSq > 1.0E-5F ? -dz * invHoriz * halfWidth : halfWidth;
        float perpZ = horizLenSq > 1.0E-5F ? dx * invHoriz * halfWidth : 0.0F;

        // Subtle catenary sag in flight, taut straight line while zipping back
        float sag = entity.isReturning()
            ? 0.0F
            : Math.min(1.4F, (float) Math.sqrt(totalLenSq) * 0.045F);

        poseStack.pushPose();
        poseStack.translate(0.0, 0.14, 0.0);
        Matrix4f matrix = poseStack.last().pose();
        VertexConsumer consumer = buffer.getBuffer(RenderType.leash());

        // Ribbon 1 (horizontal spread)
        for (int i = 0; i <= SILK_SEGMENTS; i++) {
            float t = (float) i / SILK_SEGMENTS;
            addSilkVertexPair(consumer, matrix, dx, dy, dz, sag, t, perpX, 0.0F, perpZ, i);
        }
        // Ribbon 2 (vertical spread so strand is visible from above and below too)
        for (int i = SILK_SEGMENTS; i >= 0; i--) {
            float t = (float) i / SILK_SEGMENTS;
            addSilkVertexPair(consumer, matrix, dx, dy, dz, sag, t, 0.0F, halfWidth, 0.0F, i);
        }

        poseStack.popPose();
    }

    private static void addSilkVertexPair(
        VertexConsumer consumer,
        Matrix4f matrix,
        float dx,
        float dy,
        float dz,
        float sag,
        float t,
        float offX,
        float offY,
        float offZ,
        int segIndex
    ) {
        float px = dx * t;
        float py = dy * t - sag * 4.0F * t * (1.0F - t);
        float pz = dz * t;

        // Subtle pearly shimmer alternating along the silk thread
        float shade = (segIndex % 2 == 0) ? 0.96F : 0.85F;
        float r = shade * 0.94F;
        float g = shade * 0.97F;
        float b = shade;

        consumer.addVertex(matrix, px - offX, py - offY, pz - offZ)
            .setColor(r, g, b, 1.0F)
            .setLight(LightTexture.FULL_BRIGHT);
        consumer.addVertex(matrix, px + offX, py + offY, pz + offZ)
            .setColor(r, g, b, 1.0F)
            .setLight(LightTexture.FULL_BRIGHT);
    }

    @Override
    public ResourceLocation getTextureLocation(SilklineSpiderEntity entity) {
        return SPIDER_TEXTURE;
    }
}
