package com.leclowndu93150.loottickets.client;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.item.BaseInABoxItem;
import com.leclowndu93150.loottickets.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.List;

/**
 * Renders a live 3D wireframe bounding box + door marker whenever the player holds Base in a Box
 * and aims at a block: green when the 7x5x7 footprint is clear, red (highlighting each obstructing
 * block) when blocked.
 */
@EventBusSubscriber(modid = LootTickets.MODID, value = Dist.CLIENT)
public class BaseInABoxPreviewRenderer {

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null) {
            return;
        }
        boolean holdingBox = player.getMainHandItem().is(ModItems.BASE_IN_A_BOX.get())
            || player.getOffhandItem().is(ModItems.BASE_IN_A_BOX.get());
        if (!holdingBox) {
            return;
        }
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }

        Direction forward = player.getDirection();
        BlockPos origin = BaseInABoxItem.computeOrigin(hit.getBlockPos(), hit.getDirection(), mc.level);
        List<BlockPos> obstructions = BaseInABoxItem.findObstructions(mc.level, origin, forward);
        boolean clear = obstructions.isEmpty();

        BlockPos c1 = BaseInABoxItem.localToWorld(origin, forward, -BaseInABoxItem.HALF_WIDTH, 0, 0);
        BlockPos c2 = BaseInABoxItem.localToWorld(origin, forward, BaseInABoxItem.HALF_WIDTH, BaseInABoxItem.HEIGHT - 1, BaseInABoxItem.DEPTH - 1);

        double minX = Math.min(c1.getX(), c2.getX());
        double minY = Math.min(c1.getY(), c2.getY());
        double minZ = Math.min(c1.getZ(), c2.getZ());
        double maxX = Math.max(c1.getX(), c2.getX()) + 1.0;
        double maxY = Math.max(c1.getY(), c2.getY()) + 1.0;
        double maxZ = Math.max(c1.getZ(), c2.getZ()) + 1.0;

        Vec3 cam = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);

        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        VertexConsumer vc = bufferSource.getBuffer(RenderType.lines());

        // Outer 7x5x7 cabin bounding wireframe
        float r = clear ? 0.25F : 1.0F;
        float g = clear ? 0.95F : 0.24F;
        float b = clear ? 0.45F : 0.24F;
        LevelRenderer.renderLineBox(poseStack, vc, minX, minY, minZ, maxX, maxY, maxZ, r, g, b, 0.9F);

        // Floor plane outline (ry=0..1)
        LevelRenderer.renderLineBox(poseStack, vc, minX, minY, minZ, maxX, minY + 1.0, maxZ, r, g, b, 0.45F);

        // Door indicator box (rx=0, ry=0..1, rz=0) in bright gold so you know where the tent entrance faces
        BlockPos doorBase = BaseInABoxItem.localToWorld(origin, forward, 0, 0, 0);
        LevelRenderer.renderLineBox(
            poseStack, vc,
            doorBase.getX() + 0.06, doorBase.getY() + 0.02, doorBase.getZ() + 0.06,
            doorBase.getX() + 0.94, doorBase.getY() + 1.98, doorBase.getZ() + 0.94,
            1.0F, 0.85F, 0.25F, 0.95F
        );

        // Highlight offending blocks in bright red (capped at 48 for clarity)
        int shown = Math.min(obstructions.size(), 48);
        for (int i = 0; i < shown; i++) {
            BlockPos ob = obstructions.get(i);
            LevelRenderer.renderLineBox(
                poseStack, vc,
                ob.getX() + 0.04, ob.getY() + 0.04, ob.getZ() + 0.04,
                ob.getX() + 0.96, ob.getY() + 0.96, ob.getZ() + 0.96,
                1.0F, 0.18F, 0.18F, 0.85F
            );
        }

        bufferSource.endBatch(RenderType.lines());
        poseStack.popPose();
    }
}
