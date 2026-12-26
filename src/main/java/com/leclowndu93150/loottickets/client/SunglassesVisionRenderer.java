package com.leclowndu93150.loottickets.client;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.network.SunglassesVisionSyncPayload;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Renders through-wall Chest Vision outlines (gold for unopened loot containers, cyan for normal storage)
 * and Structure Sight sky-beam markers + floating distance labels for loaded structures.
 */
@EventBusSubscriber(modid = LootTickets.MODID, value = Dist.CLIENT)
public class SunglassesVisionRenderer {

    private static ResourceLocation cachedDimension = null;
    private static List<BlockPos> unopenedLootChests = List.of();
    private static List<BlockPos> normalChests = List.of();
    private static List<SunglassesVisionSyncPayload.StructureMarker> structures = List.of();

    public static void update(SunglassesVisionSyncPayload payload) {
        cachedDimension = payload.dimensionId();
        unopenedLootChests = List.copyOf(payload.unopenedLootChests());
        normalChests = List.copyOf(payload.normalChests());
        structures = List.copyOf(payload.structures());
    }

    public static void clear() {
        cachedDimension = null;
        unopenedLootChests = List.of();
        normalChests = List.of();
        structures = List.of();
    }

    @SubscribeEvent
    public static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        if (cachedDimension == null || (unopenedLootChests.isEmpty() && normalChests.isEmpty() && structures.isEmpty())) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !mc.level.dimension().location().equals(cachedDimension)) {
            return;
        }

        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        PoseStack poseStack = event.getPoseStack();
        long gameTime = mc.level.getGameTime();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float pulse = 0.72F + 0.28F * (float) Math.sin((gameTime + partialTick) * 0.14);

        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);
        RenderSystem.disableDepthTest();

        VertexConsumer lineConsumer = bufferSource.getBuffer(RenderType.lines());

        // Gold wireframe boxes for unopened loot chests / barrels / pots
        for (BlockPos pos : unopenedLootChests) {
            double x = pos.getX();
            double y = pos.getY();
            double z = pos.getZ();
            LevelRenderer.renderLineBox(
                poseStack, lineConsumer,
                x + 0.03, y + 0.03, z + 0.03,
                x + 0.97, y + 0.97, z + 0.97,
                1.0F, 0.84F, 0.20F, 0.85F * pulse
            );
            LevelRenderer.renderLineBox(
                poseStack, lineConsumer,
                x + 0.16, y + 0.16, z + 0.16,
                x + 0.84, y + 0.84, z + 0.84,
                1.0F, 0.96F, 0.65F, 0.55F * pulse
            );
        }

        // Cool cyan wireframe boxes for normal storage containers (when All Chests is toggled on)
        for (BlockPos pos : normalChests) {
            double x = pos.getX();
            double y = pos.getY();
            double z = pos.getZ();
            LevelRenderer.renderLineBox(
                poseStack, lineConsumer,
                x + 0.05, y + 0.05, z + 0.05,
                x + 0.95, y + 0.95, z + 0.95,
                0.34F, 0.82F, 0.96F, 0.55F
            );
        }

        // Violet/magenta beacon pillars for Structure Sight
        PoseStack.Pose pose = poseStack.last();
        for (SunglassesVisionSyncPayload.StructureMarker marker : structures) {
            BlockPos c = marker.center();
            double cx = c.getX() + 0.5;
            double cy = c.getY() + 0.5;
            double cz = c.getZ() + 0.5;
            double topY = cy + 36.0;

            LevelRenderer.renderLineBox(
                poseStack, lineConsumer,
                cx - 0.6, cy - 0.6, cz - 0.6,
                cx + 0.6, cy + 0.6, cz + 0.6,
                0.86F, 0.45F, 1.0F, 0.80F * pulse
            );

            // Subtle vertical sky-beam spine
            drawLine(lineConsumer, pose, cx, cy + 0.6, cz, cx, topY, cz, 0.82F, 0.48F, 1.0F, 0.65F * pulse);
            drawLine(lineConsumer, pose, cx - 0.35, topY - 1.2, cz, cx + 0.35, topY - 1.2, cz, 0.98F, 0.85F, 1.0F, 0.85F * pulse);
            drawLine(lineConsumer, pose, cx, topY - 1.2, cz - 0.35, cx, topY - 1.2, cz + 0.35, 0.98F, 0.85F, 1.0F, 0.85F * pulse);
        }

        bufferSource.endBatch(RenderType.lines());

        // Floating billboarded structure labels
        if (!structures.isEmpty()) {
            Font font = mc.font;
            for (SunglassesVisionSyncPayload.StructureMarker marker : structures) {
                BlockPos c = marker.center();
                double wx = c.getX() + 0.5;
                double wy = c.getY() + 3.0;
                double wz = c.getZ() + 0.5;
                double dist = Math.sqrt(cam.distanceToSqr(wx, wy, wz));
                int meters = (int) Math.round(dist);

                // Clamp label projection distance so far-away structures stay crisp and legible
                double renderDist = Math.min(dist, 48.0);
                double ratio = dist > 1e-3 ? (renderDist / dist) : 1.0;
                double lx = cam.x + (wx - cam.x) * ratio;
                double ly = cam.y + (wy - cam.y) * ratio;
                double lz = cam.z + (wz - cam.z) * ratio;

                String label = marker.displayName() + " (" + meters + "m)";
                float scale = (float) Math.max(0.025, renderDist * 0.0024);

                poseStack.pushPose();
                poseStack.translate(lx, ly, lz);
                poseStack.mulPose(camera.rotation());
                poseStack.scale(scale, -scale, scale);

                Matrix4f matrix = poseStack.last().pose();
                float halfW = -font.width(label) / 2.0F;
                font.drawInBatch(
                    label, halfW, 0.0F, 0xFFF3D6FF, false, matrix,
                    bufferSource, Font.DisplayMode.SEE_THROUGH, 0x80180B26, LightTexture.FULL_BRIGHT
                );
                poseStack.popPose();
            }
            bufferSource.endBatch();
        }

        RenderSystem.enableDepthTest();
        poseStack.popPose();
    }

    private static void drawLine(
        VertexConsumer consumer,
        PoseStack.Pose pose,
        double x1, double y1, double z1,
        double x2, double y2, double z2,
        float r, float g, float b, float a
    ) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double dz = z2 - z1;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        float nx = len > 1e-4 ? (float) (dx / len) : 0.0F;
        float ny = len > 1e-4 ? (float) (dy / len) : 1.0F;
        float nz = len > 1e-4 ? (float) (dz / len) : 0.0F;
        consumer.addVertex(pose, (float) x1, (float) y1, (float) z1)
            .setColor(r, g, b, a)
            .setNormal(pose, nx, ny, nz);
        consumer.addVertex(pose, (float) x2, (float) y2, (float) z2)
            .setColor(r, g, b, a)
            .setNormal(pose, nx, ny, nz);
    }
}
