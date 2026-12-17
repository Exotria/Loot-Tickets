package com.leclowndu93150.loottickets.client;

import com.leclowndu93150.loottickets.block.GlowMarkBlock;
import com.leclowndu93150.loottickets.block.GlowTextMarkBlockEntity;
import com.leclowndu93150.loottickets.component.GlowMarkerData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Optimized 1x1 BlockEntityRenderer used ONLY for GlowTextMarkBlock (symbols are chunk-baked!).
 * Optimizations:
 *  - Strict 1x1x1 render AABB (accurate frustum & occlusion culling)
 *  - 48-block view distance
 *  - Camera backface culling (~50% fewer submissions in caves)
 *  - Cached laid-out text lines, widths, and scale on the BlockEntity (zero per-frame allocations)
 *  - Distance-LOD outline: crisp 8-way outline within 28 blocks, single-pass glowing text beyond
 */
public class GlowTextMarkBlockEntityRenderer implements BlockEntityRenderer<GlowTextMarkBlockEntity> {

    private static final float SURFACE_OFFSET = -0.485F;
    private static final int LINE_HEIGHT = 10;
    private static final double OUTLINE_LOD_DIST_SQ = 28.0 * 28.0;

    private final Font font;

    public GlowTextMarkBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override
    public AABB getRenderBoundingBox(GlowTextMarkBlockEntity blockEntity) {
        return new AABB(blockEntity.getBlockPos());
    }

    @Override
    public int getViewDistance() {
        return 48;
    }

    @Override
    public void render(
        GlowTextMarkBlockEntity blockEntity,
        float partialTick,
        PoseStack poseStack,
        MultiBufferSource bufferSource,
        int packedLight,
        int packedOverlay
    ) {
        String text = blockEntity.getText();
        if (text == null || text.isBlank()) {
            return;
        }

        Direction facing = blockEntity.getBlockState().getValue(GlowMarkBlock.FACING);

        // Camera backface culling + distance check for outline LOD
        Vec3 camPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        BlockPos pos = blockEntity.getBlockPos();
        double dx = camPos.x - (pos.getX() + 0.5 + facing.getStepX() * SURFACE_OFFSET);
        double dy = camPos.y - (pos.getY() + 0.5 + facing.getStepY() * SURFACE_OFFSET);
        double dz = camPos.z - (pos.getZ() + 0.5 + facing.getStepZ() * SURFACE_OFFSET);
        double dot = dx * facing.getStepX() + dy * facing.getStepY() + dz * facing.getStepZ();
        if (dot < -0.05) {
            return;
        }

        // Populate client layout cache once per edit/load (zero allocations on subsequent frames!)
        if (!blockEntity.hasLayoutCache()) {
            buildLayoutCache(blockEntity, text);
        }

        List<FormattedCharSequence> lines = blockEntity.getCachedLines();
        float[] lineOffsets = blockEntity.getCachedLineOffsets();
        if (lines == null || lineOffsets == null || lines.isEmpty()) {
            return;
        }

        float scale = blockEntity.getCachedScale();
        float startY = blockEntity.getCachedStartY();
        Direction orientation = blockEntity.getOrientation();

        poseStack.pushPose();
        poseStack.translate(0.5, 0.5, 0.5);
        applyFaceRotation(poseStack, facing, orientation);
        poseStack.translate(0.0, 0.0, SURFACE_OFFSET);
        poseStack.scale(scale, -scale, scale);

        int fgColor = 0xFF000000 | blockEntity.getGlowRgb();
        Matrix4f mat = poseStack.last().pose();
        double distSq = dx * dx + dy * dy + dz * dz;

        if (distSq <= OUTLINE_LOD_DIST_SQ) {
            int outlineColor = 0xFF000000 | blockEntity.getOutlineRgb();
            for (int i = 0; i < lines.size(); i++) {
                this.font.drawInBatch8xOutline(
                    lines.get(i),
                    lineOffsets[i],
                    startY + i * LINE_HEIGHT,
                    fgColor,
                    outlineColor,
                    mat,
                    bufferSource,
                    LightTexture.FULL_BRIGHT
                );
            }
        } else {
            for (int i = 0; i < lines.size(); i++) {
                this.font.drawInBatch(
                    lines.get(i),
                    lineOffsets[i],
                    startY + i * LINE_HEIGHT,
                    fgColor,
                    false,
                    mat,
                    bufferSource,
                    Font.DisplayMode.NORMAL,
                    0,
                    LightTexture.FULL_BRIGHT
                );
            }
        }

        poseStack.popPose();
    }

    /**
     * Splits text on explicit newline characters (preserving blank spacer lines between paragraphs),
     * auto-wraps long lines cleanly to sign width (84 font px), and caps at MAX_TEXT_LINES (6).
     * Shared by the in-world BER and the GlowMarkerScreen live preview so both match 1:1.
     */
    public static List<FormattedCharSequence> layoutLines(Font font, String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
        String[] rawParagraphs = normalized.split("\n", -1);

        // Trim trailing blank lines so pressing Enter at the end doesn't push text off-center
        int lastNonEmpty = rawParagraphs.length - 1;
        while (lastNonEmpty > 0 && rawParagraphs[lastNonEmpty].isBlank()) {
            lastNonEmpty--;
        }

        java.util.ArrayList<FormattedCharSequence> result = new java.util.ArrayList<>(GlowMarkerData.MAX_TEXT_LINES);
        for (int p = 0; p <= lastNonEmpty && result.size() < GlowMarkerData.MAX_TEXT_LINES; p++) {
            String para = rawParagraphs[p];
            if (para.isEmpty()) {
                result.add(FormattedCharSequence.EMPTY);
            } else if (font.width(para) > 84) {
                for (FormattedCharSequence wrapped : font.split(Component.literal(para), 84)) {
                    if (result.size() >= GlowMarkerData.MAX_TEXT_LINES) {
                        break;
                    }
                    result.add(wrapped);
                }
            } else {
                result.add(Component.literal(para).getVisualOrderText());
            }
        }
        return result;
    }

    private void buildLayoutCache(GlowTextMarkBlockEntity blockEntity, String text) {
        List<FormattedCharSequence> lines = layoutLines(this.font, text);
        if (lines.isEmpty()) {
            blockEntity.setLayoutCache(List.of(), new float[0], 0.02F, 0.0F);
            return;
        }

        int maxLineWidth = 1;
        float[] offsets = new float[lines.size()];
        for (int i = 0; i < lines.size(); i++) {
            int w = this.font.width(lines.get(i));
            maxLineWidth = Math.max(maxLineWidth, w);
            offsets[i] = -w / 2.0F;
        }

        int totalHeightPx = Math.max(9, lines.size() * LINE_HEIGHT - 1);
        float baseScale = switch (blockEntity.getSize()) {
            case GlowMarkerData.SIZE_SMALL -> 0.013F;
            case GlowMarkerData.SIZE_MEDIUM -> 0.022F;
            case GlowMarkerData.SIZE_XL -> 0.056F;
            default -> 0.036F; // SIZE_LARGE
        };

        float scale = Math.min(baseScale, Math.min(0.90F / maxLineWidth, 0.88F / totalHeightPx));
        float startY = -totalHeightPx / 2.0F;
        blockEntity.setLayoutCache(lines, offsets, scale, startY);
    }

    private static void applyFaceRotation(PoseStack poseStack, Direction facing, Direction orientation) {
        switch (facing) {
            case SOUTH -> { /* +Z outward, +Y up, +X right */ }
            case NORTH -> poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            case EAST  -> poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
            case WEST  -> poseStack.mulPose(Axis.YP.rotationDegrees(-90.0F));
            case UP -> {
                poseStack.mulPose(Axis.YP.rotationDegrees(horizontalYaw(orientation)));
                poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            }
            case DOWN -> {
                poseStack.mulPose(Axis.YP.rotationDegrees(horizontalYaw(orientation)));
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            }
        }
    }

    private static float horizontalYaw(Direction orientation) {
        return switch (orientation) {
            case WEST -> 90.0F;
            case SOUTH -> 180.0F;
            case EAST -> -90.0F;
            default -> 0.0F; // NORTH
        };
    }
}
