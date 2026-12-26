package com.leclowndu93150.loottickets.client;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.item.BaseInABoxItem;
import com.leclowndu93150.loottickets.item.BaseInABoxV2Item;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.List;

/**
 * Draws a live placement wireframe preview while holding Base in a Box (7x5x7 cabin)
 * or Base in a Box v2 (3x3x3 unfolding tent), highlighting any obstructed blocks in red.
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

        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        boolean holdingV1 = main.is(ModItems.BASE_IN_A_BOX.get()) || off.is(ModItems.BASE_IN_A_BOX.get());
        boolean holdingV2 = main.is(ModItems.BASE_IN_A_BOX_V2.get()) || off.is(ModItems.BASE_IN_A_BOX_V2.get());
        if (!holdingV1 && !holdingV2) {
            return;
        }
        if (!(mc.hitResult instanceof BlockHitResult bhr) || bhr.getType() != HitResult.Type.BLOCK) {
            return;
        }

        boolean isV2 = main.is(ModItems.BASE_IN_A_BOX_V2.get()) || (!main.is(ModItems.BASE_IN_A_BOX.get()) && holdingV2);
        Direction forward = player.getDirection();
        BlockPos origin = isV2
            ? BaseInABoxV2Item.computeOrigin(bhr.getBlockPos(), bhr.getDirection(), mc.level)
            : BaseInABoxItem.computeOrigin(bhr.getBlockPos(), bhr.getDirection(), mc.level);
        List<BlockPos> obstructions = isV2
            ? BaseInABoxV2Item.findObstructions(mc.level, origin, forward)
            : BaseInABoxItem.findObstructions(mc.level, origin, forward);

        int hw = isV2 ? BaseInABoxV2Item.HALF_WIDTH : BaseInABoxItem.HALF_WIDTH;
        int height = isV2 ? BaseInABoxV2Item.HEIGHT : BaseInABoxItem.HEIGHT;
        int depth = isV2 ? BaseInABoxV2Item.DEPTH : BaseInABoxItem.DEPTH;
        int doorY0 = isV2 ? 0 : 1;
        int doorY1 = isV2 ? 1 : 2;

        Vec3 cam = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);

        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.lines());

        BlockPos c0 = isV2
            ? BaseInABoxV2Item.localToWorld(origin, forward, -hw, 0, 0)
            : BaseInABoxItem.localToWorld(origin, forward, -hw, 0, 0);
        BlockPos c1 = isV2
            ? BaseInABoxV2Item.localToWorld(origin, forward, hw, height - 1, depth - 1)
            : BaseInABoxItem.localToWorld(origin, forward, hw, height - 1, depth - 1);
        AABB bounds = new AABB(
            Math.min(c0.getX(), c1.getX()),
            Math.min(c0.getY(), c1.getY()),
            Math.min(c0.getZ(), c1.getZ()),
            Math.max(c0.getX(), c1.getX()) + 1.0,
            Math.max(c0.getY(), c1.getY()) + 1.0,
            Math.max(c0.getZ(), c1.getZ()) + 1.0
        );

        boolean ok = obstructions.isEmpty();
        LevelRenderer.renderLineBox(
            poseStack, consumer, bounds,
            ok ? 0.25F : 1.0F,
            ok ? 0.95F : 0.25F,
            ok ? 0.45F : 0.25F,
            0.9F
        );

        // Front entrance marker
        BlockPos d0 = isV2
            ? BaseInABoxV2Item.localToWorld(origin, forward, 0, doorY0, 0)
            : BaseInABoxItem.localToWorld(origin, forward, 0, doorY0, 0);
        BlockPos d1 = isV2
            ? BaseInABoxV2Item.localToWorld(origin, forward, 0, doorY1, 0)
            : BaseInABoxItem.localToWorld(origin, forward, 0, doorY1, 0);
        AABB doorBox = new AABB(
            Math.min(d0.getX(), d1.getX()) + 0.08,
            Math.min(d0.getY(), d1.getY()),
            Math.min(d0.getZ(), d1.getZ()) + 0.08,
            Math.max(d0.getX(), d1.getX()) + 0.92,
            Math.max(d0.getY(), d1.getY()) + 1.0,
            Math.max(d0.getZ(), d1.getZ()) + 0.92
        );
        LevelRenderer.renderLineBox(poseStack, consumer, doorBox, 1.0F, 0.85F, 0.25F, 0.95F);

        for (int i = 0; i < Math.min(24, obstructions.size()); i++) {
            BlockPos bp = obstructions.get(i);
            LevelRenderer.renderLineBox(
                poseStack, consumer,
                new AABB(bp).inflate(0.01),
                1.0F, 0.2F, 0.2F, 0.95F
            );
        }

        bufferSource.endBatch(RenderType.lines());
        poseStack.popPose();
    }
}
