package com.leclowndu93150.loottickets.client;

import com.leclowndu93150.loottickets.LootTickets;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders the temporary magical Catmull-Rom trail spline queried from a Trail Flag.
 * Uses a dual-pass renderer so the spline is faintly visible through walls (Pass 1)
 * while glowing richly with counter-twisted helical aurora ribbons, traveling comet
 * pulses, rotating crystal star beacons, and soft sparkle particles in view (Pass 2).
 */
@EventBusSubscriber(modid = LootTickets.MODID, value = Dist.CLIENT)
public class TrailSplineRenderer {

    private static final long DISPLAY_DURATION_TICKS = 340L; // 17 seconds
    private static final int SUBDIVISIONS_PER_SEGMENT = 10;

    private static ResourceLocation activeDimension = null;
    private static List<Vec3> sampledPoints = List.of();
    private static List<Vec3> rawWaypoints = List.of();
    private static boolean activeForward = false;
    private static long expiresAtTick = 0L;
    private static long lastParticleTick = -1L;

    public static void setSpline(ResourceLocation dimensionId, List<BlockPos> waypoints, boolean forward) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || waypoints.size() < 2) {
            clear();
            return;
        }
        List<Vec3> pts = new ArrayList<>(waypoints.size());
        for (BlockPos p : waypoints) {
            pts.add(new Vec3(p.getX() + 0.5, p.getY() + 0.85, p.getZ() + 0.5));
        }
        rawWaypoints = List.copyOf(pts);
        sampledPoints = buildCatmullRom(pts);
        activeDimension = dimensionId;
        activeForward = forward;
        expiresAtTick = mc.level.getGameTime() + DISPLAY_DURATION_TICKS;
        lastParticleTick = -1L;
    }

    public static void clear() {
        activeDimension = null;
        sampledPoints = List.of();
        rawWaypoints = List.of();
        expiresAtTick = 0L;
        lastParticleTick = -1L;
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

        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float time = now + partial;
        long remaining = expiresAtTick - now;
        float fade = remaining < 70L ? (remaining / 70.0F) : 1.0F;
        float globalAlpha = Math.max(0.06F, fade);

        // Throttled gentle sparkle particles along nearby visible spline points (zero lag)
        if (!mc.isPaused() && now - lastParticleTick >= 5L && sampledPoints.size() >= 2) {
            lastParticleTick = now;
            Vec3 camPos = event.getCamera().getPosition();
            for (int k = 0; k < 2; k++) {
                int idx = mc.level.random.nextInt(sampledPoints.size());
                Vec3 pt = sampledPoints.get(idx);
                if (pt.distanceToSqr(camPos) <= 48.0 * 48.0) {
                    double ox = (mc.level.random.nextDouble() - 0.5) * 0.28;
                    double oy = (mc.level.random.nextDouble() - 0.5) * 0.28;
                    double oz = (mc.level.random.nextDouble() - 0.5) * 0.28;
                    mc.level.addParticle(
                        k == 0 ? ParticleTypes.END_ROD : ParticleTypes.GLOW,
                        pt.x + ox, pt.y + oy, pt.z + oz,
                        0.0, 0.015, 0.0
                    );
                }
            }
        }

        // Color palettes:
        // Follow Back (home): emerald -> luminous aqua -> starlight mint
        // Follow Forward (journey): warm amber -> goldenrod -> sunlit ivory
        float cr = activeForward ? 1.00F : 0.25F;
        float cg = activeForward ? 0.80F : 0.96F;
        float cb = activeForward ? 0.22F : 0.82F;

        float r1r = activeForward ? 1.00F : 0.36F;
        float r1g = activeForward ? 0.58F : 0.72F;
        float r1b = activeForward ? 0.95F : 1.00F;

        float r2r = activeForward ? 1.00F : 0.65F;
        float r2g = activeForward ? 0.96F : 1.00F;
        float r2b = activeForward ? 0.60F : 0.62F;

        Vec3 cam = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);

        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        PoseStack.Pose pose = poseStack.last();

        int count = sampledPoints.size();

        // Precompute gentle helical aurora ribbon points
        List<Vec3> helixA = new ArrayList<>(count);
        List<Vec3> helixB = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            Vec3 p = sampledPoints.get(i);
            Vec3 prev = sampledPoints.get(Math.max(0, i - 1));
            Vec3 next = sampledPoints.get(Math.min(count - 1, i + 1));
            Vec3 tangent = next.subtract(prev);
            double tLen = tangent.length();
            if (tLen < 1e-4) {
                tangent = new Vec3(1.0, 0.0, 0.0);
            } else {
                tangent = tangent.scale(1.0 / tLen);
            }
            Vec3 upRef = Math.abs(tangent.y) > 0.9 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
            Vec3 side = tangent.cross(upRef).normalize();
            Vec3 binorm = side.cross(tangent).normalize();

            double phase = i * 0.55 - time * 0.24;
            double radius = 0.19 + 0.05 * Math.sin(i * 0.28 + time * 0.11);
            Vec3 offA = side.scale(Math.cos(phase) * radius).add(binorm.scale(Math.sin(phase) * radius));
            Vec3 offB = side.scale(Math.cos(phase + Math.PI) * radius).add(binorm.scale(Math.sin(phase + Math.PI) * radius));
            helixA.add(p.add(offA));
            helixB.add(p.add(offB));
        }

        // --- PASS 1: Faint dreamy see-through silhouette visible through walls ---
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        VertexConsumer ghostConsumer = bufferSource.getBuffer(RenderType.lines());
        for (int i = 0; i < count - 1; i++) {
            float wave = 0.72F + 0.28F * (float) Math.sin(i * 0.35 - time * 0.22);
            float ghostAlpha = globalAlpha * 0.24F * wave;
            drawSegment(ghostConsumer, pose, sampledPoints.get(i), sampledPoints.get(i + 1), cr, cg, cb, ghostAlpha);
        }
        float ghostWpAlpha = globalAlpha * 0.25F;
        for (int w = 0; w < rawWaypoints.size(); w++) {
            drawCrystalBeacon(ghostConsumer, pose, rawWaypoints.get(w), 0.22F, time * 0.06F + w * 0.7F, cr, cg, cb, ghostWpAlpha);
        }
        bufferSource.endBatch(RenderType.lines());

        // --- PASS 2: Full luminous magical aurora spline in direct view ---
        RenderSystem.enableDepthTest();
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.lines());

        // Traveling comet surge position looping smoothly along the trail
        float cometSpan = Math.max(8.0F, (float) count);
        float cometPos = (time * 0.85F) % cometSpan;

        for (int i = 0; i < count - 1; i++) {
            float distToComet = Math.abs(i - cometPos);
            distToComet = Math.min(distToComet, cometSpan - distToComet);
            float cometBoost = (float) Math.exp(-(distToComet * distToComet) / 14.0);

            float coreAlpha = Math.min(1.0F, globalAlpha * (0.72F + 0.28F * cometBoost));
            float er = lerp(cr, 1.0F, cometBoost * 0.82F);
            float eg = lerp(cg, 1.0F, cometBoost * 0.82F);
            float eb = lerp(cb, 1.0F, cometBoost * 0.82F);

            Vec3 a = sampledPoints.get(i);
            Vec3 bPt = sampledPoints.get(i + 1);
            // Bright central energy beam + subtle inner halo
            drawSegment(consumer, pose, a, bPt, er, eg, eb, coreAlpha);
            drawSegment(consumer, pose, a.add(0, 0.055, 0), bPt.add(0, 0.055, 0), er, eg, eb, coreAlpha * 0.55F);

            // Counter-twisted magical helical ribbons
            float ribAlpha = Math.min(1.0F, globalAlpha * (0.52F + 0.38F * cometBoost));
            drawSegment(consumer, pose, helixA.get(i), helixA.get(i + 1), r1r, r1g, r1b, ribAlpha);
            drawSegment(consumer, pose, helixB.get(i), helixB.get(i + 1), r2r, r2g, r2b, ribAlpha);

            // Occasional shimmering rung linking the ribbons
            if (i % 6 == 0) {
                drawSegment(consumer, pose, helixA.get(i), helixB.get(i), 1.0F, 1.0F, 0.95F, ribAlpha * 0.45F);
            }
        }

        // Rotating 3D double-diamond crystal star beacons at each waypoint node
        for (int w = 0; w < rawWaypoints.size(); w++) {
            Vec3 wp = rawWaypoints.get(w);
            float pulse = 0.82F + 0.18F * (float) Math.sin(time * 0.16F + w * 0.8F);
            float angle = time * 0.09F + w * 0.7F;
            drawCrystalBeacon(consumer, pose, wp, 0.28F * pulse, angle, 1.0F, 0.98F, 0.88F, globalAlpha * 0.95F);
            drawCrystalBeacon(consumer, pose, wp, 0.16F, -angle * 1.4F, r1r, r1g, r1b, globalAlpha * 0.85F);
        }

        bufferSource.endBatch(RenderType.lines());
        RenderSystem.depthMask(true);
        poseStack.popPose();
    }

    private static void drawCrystalBeacon(
        VertexConsumer consumer,
        PoseStack.Pose pose,
        Vec3 center,
        float radius,
        float yawRad,
        float r, float g, float b, float alpha
    ) {
        double cos = Math.cos(yawRad);
        double sin = Math.sin(yawRad);
        Vec3 top = center.add(0, radius * 1.35, 0);
        Vec3 bot = center.add(0, -radius * 1.35, 0);
        Vec3 p0 = center.add(cos * radius, 0, sin * radius);
        Vec3 p1 = center.add(-sin * radius, 0, cos * radius);
        Vec3 p2 = center.add(-cos * radius, 0, -sin * radius);
        Vec3 p3 = center.add(sin * radius, 0, -cos * radius);

        drawSegment(consumer, pose, top, p0, r, g, b, alpha);
        drawSegment(consumer, pose, top, p1, r, g, b, alpha);
        drawSegment(consumer, pose, top, p2, r, g, b, alpha);
        drawSegment(consumer, pose, top, p3, r, g, b, alpha);

        drawSegment(consumer, pose, bot, p0, r, g, b, alpha * 0.8F);
        drawSegment(consumer, pose, bot, p1, r, g, b, alpha * 0.8F);
        drawSegment(consumer, pose, bot, p2, r, g, b, alpha * 0.8F);
        drawSegment(consumer, pose, bot, p3, r, g, b, alpha * 0.8F);

        drawSegment(consumer, pose, p0, p1, r, g, b, alpha * 0.7F);
        drawSegment(consumer, pose, p1, p2, r, g, b, alpha * 0.7F);
        drawSegment(consumer, pose, p2, p3, r, g, b, alpha * 0.7F);
        drawSegment(consumer, pose, p3, p0, r, g, b, alpha * 0.7F);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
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
