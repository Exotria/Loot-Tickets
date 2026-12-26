package com.leclowndu93150.loottickets.client;

import com.leclowndu93150.loottickets.LootTickets;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders the temporary ghostly Catmull-Rom trail spline queried from a Trail Flag,
 * accompanied by sparkly particles flowing along the spline in the selected direction.
 * Completely idle (zero render work) until a player right-clicks a Trail Flag with Trail Sight.
 */
@EventBusSubscriber(modid = LootTickets.MODID, value = Dist.CLIENT)
public class TrailSplineRenderer {

    private static final long DISPLAY_DURATION_TICKS = 300L; // 15 seconds
    private static final int SUBDIVISIONS_PER_SEGMENT = 8;

    private static final DustParticleOptions BACK_DUST =
        new DustParticleOptions(new Vector3f(0.28F, 0.96F, 0.78F), 0.75F);
    private static final DustParticleOptions FORWARD_DUST =
        new DustParticleOptions(new Vector3f(1.0F, 0.82F, 0.25F), 0.75F);

    private static ResourceLocation activeDimension = null;
    private static List<Vec3> sampledPoints = List.of();
    private static List<Vec3> rawWaypoints = List.of();
    private static boolean activeForward = false;
    private static long expiresAtTick = 0L;

    public static void setSpline(ResourceLocation dimensionId, List<BlockPos> waypoints, boolean forward) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || waypoints.size() < 2) {
            clear();
            return;
        }
        List<Vec3> pts = new ArrayList<>(waypoints.size());
        for (BlockPos p : waypoints) {
            pts.add(new Vec3(p.getX() + 0.5, p.getY() + 0.9, p.getZ() + 0.5));
        }
        rawWaypoints = List.copyOf(pts);
        sampledPoints = buildCatmullRom(pts);
        activeDimension = dimensionId;
        activeForward = forward;
        expiresAtTick = mc.level.getGameTime() + DISPLAY_DURATION_TICKS;
    }

    public static void clear() {
        activeDimension = null;
        sampledPoints = List.of();
        rawWaypoints = List.of();
        expiresAtTick = 0L;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (sampledPoints.size() < 2 || activeDimension == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused() || !mc.level.dimension().location().equals(activeDimension)) {
            return;
        }
        long now = mc.level.getGameTime();
        if (now >= expiresAtTick) {
            clear();
            return;
        }

        // Spawn sparkly particles flowing along sampledPoints (0 -> size-1) in the selected direction
        int segCount = sampledPoints.size() - 1;
        int waveCount = Math.max(2, Math.min(8, segCount / 10 + 2));
        double phase = (now * 0.42) % segCount;
        DustParticleOptions dust = activeForward ? FORWARD_DUST : BACK_DUST;

        for (int w = 0; w < waveCount; w++) {
            double idxF = (phase + (double) w * segCount / waveCount) % segCount;
            int idx = (int) idxF;
            double frac = idxF - idx;
            Vec3 a = sampledPoints.get(idx);
            Vec3 b = sampledPoints.get(idx + 1);
            Vec3 pos = a.lerp(b, frac);
            Vec3 diff = b.subtract(a);
            double len = diff.length();
            Vec3 vel = len > 1e-4 ? diff.scale(0.12 / len) : Vec3.ZERO;

            double ox = (mc.level.random.nextDouble() - 0.5) * 0.08;
            double oy = (mc.level.random.nextDouble() - 0.5) * 0.08;
            double oz = (mc.level.random.nextDouble() - 0.5) * 0.08;
            mc.level.addParticle(ParticleTypes.END_ROD, pos.x + ox, pos.y + oy, pos.z + oz, vel.x, vel.y, vel.z);
            if ((now + w) % 2 == 0) {
                mc.level.addParticle(dust, pos.x - ox, pos.y + 0.06, pos.z - oz, vel.x * 0.6, vel.y * 0.6, vel.z * 0.6);
            }
            if ((now + w) % 4 == 0) {
                mc.level.addParticle(ParticleTypes.GLOW, pos.x, pos.y + 0.08, pos.z, vel.x * 0.8, vel.y * 0.8, vel.z * 0.8);
            }
        }
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        if (sampledPoints.size() < 2 || activeDimension == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !mc.level.dimension().location().equals(activeDimension)) {
            return;
        }
        long now = mc.level.getGameTime();
        if (now >= expiresAtTick) {
            clear();
            return;
        }

        long remaining = expiresAtTick - now;
        float fade = remaining < 60L ? (remaining / 60.0F) : 1.0F;
        float pulse = 0.78F + 0.22F * (float) Math.sin((now + event.getPartialTick().getGameTimeDeltaPartialTick(false)) * 0.16);
        float alpha = Math.max(0.08F, fade * pulse);

        // Aqua-emerald for Follow Back (home), warm gold for Follow Forward (journey)
        float r = activeForward ? 1.0F : 0.28F;
        float g = activeForward ? 0.82F : 0.96F;
        float b = activeForward ? 0.25F : 0.78F;

        Vec3 cam = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);

        RenderSystem.disableDepthTest();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.lines());
        PoseStack.Pose pose = poseStack.last();

        for (int i = 0; i < sampledPoints.size() - 1; i++) {
            Vec3 a = sampledPoints.get(i);
            Vec3 bPt = sampledPoints.get(i + 1);
            drawSegment(consumer, pose, a, bPt, r, g, b, alpha);
            // Slightly lifted ghost companion strand for fuller visibility
            drawSegment(consumer, pose, a.add(0, 0.12, 0), bPt.add(0, 0.12, 0), r, g, b, alpha * 0.55F);
        }

        // Draw crisp diamond beacon markers at each waypoint node
        for (Vec3 wp : rawWaypoints) {
            float s = 0.22F;
            Vec3 top = wp.add(0, s, 0);
            Vec3 bot = wp.add(0, -s, 0);
            Vec3 n = wp.add(0, 0, -s);
            Vec3 so = wp.add(0, 0, s);
            Vec3 e = wp.add(s, 0, 0);
            Vec3 w = wp.add(-s, 0, 0);
            drawSegment(consumer, pose, top, n, 1.0F, 1.0F, 0.85F, alpha);
            drawSegment(consumer, pose, top, so, 1.0F, 1.0F, 0.85F, alpha);
            drawSegment(consumer, pose, top, e, 1.0F, 1.0F, 0.85F, alpha);
            drawSegment(consumer, pose, top, w, 1.0F, 1.0F, 0.85F, alpha);
            drawSegment(consumer, pose, bot, n, r, g, b, alpha * 0.8F);
            drawSegment(consumer, pose, bot, so, r, g, b, alpha * 0.8F);
            drawSegment(consumer, pose, bot, e, r, g, b, alpha * 0.8F);
            drawSegment(consumer, pose, bot, w, r, g, b, alpha * 0.8F);
        }

        bufferSource.endBatch(RenderType.lines());
        RenderSystem.enableDepthTest();
        poseStack.popPose();
    }

    private static void drawSegment(
        VertexConsumer consumer,
        PoseStack.Pose pose,
        Vec3 a,
        Vec3 b,
        float r, float g, float bl, float alpha
    ) {
        Vec3 diff = b.subtract(a);
        double len = diff.length();
        float nx = len > 1e-4 ? (float) (diff.x / len) : 0.0F;
        float ny = len > 1e-4 ? (float) (diff.y / len) : 1.0F;
        float nz = len > 1e-4 ? (float) (diff.z / len) : 0.0F;
        consumer.addVertex(pose, (float) a.x, (float) a.y, (float) a.z)
            .setColor(r, g, bl, alpha)
            .setNormal(pose, nx, ny, nz);
        consumer.addVertex(pose, (float) b.x, (float) b.y, (float) b.z)
            .setColor(r, g, bl, alpha)
            .setNormal(pose, nx, ny, nz);
    }

    private static List<Vec3> buildCatmullRom(List<Vec3> pts) {
        List<Vec3> out = new ArrayList<>((pts.size() - 1) * SUBDIVISIONS_PER_SEGMENT + 1);
        int n = pts.size();
        for (int i = 0; i < n - 1; i++) {
            Vec3 p0 = pts.get(Math.max(0, i - 1));
            Vec3 p1 = pts.get(i);
            Vec3 p2 = pts.get(i + 1);
            Vec3 p3 = pts.get(Math.min(n - 1, i + 2));
            for (int step = 0; step < SUBDIVISIONS_PER_SEGMENT; step++) {
                double t = (double) step / SUBDIVISIONS_PER_SEGMENT;
                out.add(catmullRom(p0, p1, p2, p3, t));
            }
        }
        out.add(pts.get(n - 1));
        return out;
    }

    private static Vec3 catmullRom(Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, double t) {
        double t2 = t * t;
        double t3 = t2 * t;
        double x = 0.5 * ((2.0 * p1.x) + (-p0.x + p2.x) * t + (2.0 * p0.x - 5.0 * p1.x + 4.0 * p2.x - p3.x) * t2 + (-p0.x + 3.0 * p1.x - 3.0 * p2.x + p3.x) * t3);
        double y = 0.5 * ((2.0 * p1.y) + (-p0.y + p2.y) * t + (2.0 * p0.y - 5.0 * p1.y + 4.0 * p2.y - p3.y) * t2 + (-p0.y + 3.0 * p1.y - 3.0 * p2.y + p3.y) * t3);
        double z = 0.5 * ((2.0 * p1.z) + (-p0.z + p2.z) * t + (2.0 * p0.z - 5.0 * p1.z + 4.0 * p2.z - p3.z) * t2 + (-p0.z + 3.0 * p1.z - 3.0 * p2.z + p3.z) * t3);
        return new Vec3(x, y, z);
    }
}
