package com.leclowndu93150.loottickets.client;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.block.FriendermanChestBlock;
import com.leclowndu93150.loottickets.block.FriendermanChestBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * Renders the Frienderman Chest using the exact vanilla single-chest geometry and smooth
 * lid open/close animation, reskinned with our obsidian-purple Enderman + Cat-in-the-Hat texture.
 */
@OnlyIn(Dist.CLIENT)
public class FriendermanChestRenderer implements BlockEntityRenderer<FriendermanChestBlockEntity> {

    private static final ResourceLocation TEXTURE =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "textures/entity/chest/frienderman_chest.png");

    private final ModelPart lid;
    private final ModelPart bottom;
    private final ModelPart lock;

    public FriendermanChestRenderer(BlockEntityRendererProvider.Context context) {
        ModelPart root = context.bakeLayer(ModelLayers.CHEST);
        this.bottom = root.getChild("bottom");
        this.lid = root.getChild("lid");
        this.lock = root.getChild("lock");
    }

    @Override
    public void render(
        FriendermanChestBlockEntity blockEntity,
        float partialTick,
        PoseStack poseStack,
        MultiBufferSource bufferSource,
        int packedLight,
        int packedOverlay
    ) {
        Direction facing = blockEntity.getBlockState().hasProperty(FriendermanChestBlock.FACING)
            ? blockEntity.getBlockState().getValue(FriendermanChestBlock.FACING)
            : Direction.NORTH;

        float openness = blockEntity.getOpenNess(partialTick);
        openness = 1.0F - openness;
        openness = 1.0F - openness * openness * openness;
        float lidAngle = -(openness * ((float) Math.PI / 2.0F));

        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        poseStack.translate(-0.5F, -0.5F, -0.5F);

        this.lid.xRot = lidAngle;
        this.lock.xRot = lidAngle;

        VertexConsumer vc = bufferSource.getBuffer(RenderType.entityCutout(TEXTURE));
        this.lid.render(poseStack, vc, packedLight, packedOverlay);
        this.lock.render(poseStack, vc, packedLight, packedOverlay);
        this.bottom.render(poseStack, vc, packedLight, packedOverlay);

        poseStack.popPose();
    }
}
