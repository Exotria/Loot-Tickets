package com.leclowndu93150.loottickets.event;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;
import top.theillusivec4.curios.api.client.ICurioRenderer;

@OnlyIn(Dist.CLIENT)
public class CuriosClientHelper {

    private static final ResourceLocation WORN_SUNGLASSES_TEXTURE =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "textures/entity/chilled_sunglasses_worn.png");

    public static void registerRenderers() {
        CuriosRendererRegistry.register(ModItems.CHILLED_SUNGLASSES.get(), ChilledSunglassesRenderer::new);
    }

    /**
     * Renders the worn Chilled Sunglasses as a 3D model on the player's head:
     * - Front glowing 5-pointed star frames & crystalline blue-ice lenses across the eyes
     * - Left & right blaze-rod temple arms with blue-ice cooling cuffs running back along the sides of the head
     */
    private static class ChilledSunglassesRenderer implements ICurioRenderer {

        // Atlas is 64x32:
        // Front star lenses: (0..32, 0..16) -> u: 0.0..0.5, v: 0.0..0.5
        // Side blaze-rod arm with blue-ice hinge cuff: (0..16, 16..24) -> u: 0.0..0.25, v: 0.5..0.75
        // Ear hook tip: (16..24, 16..24) -> u: 0.25..0.375, v: 0.5..0.75
        private static final float FRONT_U0 = 0.0F;
        private static final float FRONT_U1 = 0.5F;
        private static final float FRONT_V0 = 0.0F;
        private static final float FRONT_V1 = 0.5F;

        private static final float ARM_U0 = 0.0F;
        private static final float ARM_U1 = 0.25F;
        private static final float ARM_V0 = 0.5F;
        private static final float ARM_V1 = 0.75F;

        private static final float HOOK_U0 = 0.25F;
        private static final float HOOK_U1 = 0.375F;
        private static final float HOOK_V0 = 0.5F;
        private static final float HOOK_V1 = 0.75F;

        @Override
        public <T extends LivingEntity, M extends EntityModel<T>> void render(
            ItemStack stack,
            SlotContext slotContext,
            PoseStack poseStack,
            RenderLayerParent<T, M> renderLayerParent,
            MultiBufferSource renderTypeBuffer,
            int light,
            float limbSwing,
            float limbSwingAmount,
            float partialTicks,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
        ) {
            if (!(renderLayerParent.getModel() instanceof HumanoidModel<?> humanoidModel)) {
                return;
            }

            poseStack.pushPose();
            humanoidModel.head.translateAndRotate(poseStack);
            // Work in Minecraft head model units (16 units = 1 block; head is -4..4 in X/Z, -8..0 in Y)
            poseStack.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);

            VertexConsumer vc = renderTypeBuffer.getBuffer(RenderType.entityCutoutNoCull(WORN_SUNGLASSES_TEXTURE));
            PoseStack.Pose pose = poseStack.last();

            // 1. Front star lenses & glowing blaze-rod frames across eye level (just outside hat layer at z=-4.5)
            // Front face and slight inner face give crisp 3D thickness without temple arms on the forehead
            addFrontQuad(vc, pose, -5.0F, -6.6F, 5.0F, -1.6F, -4.72F, FRONT_U0, FRONT_V0, FRONT_U1, FRONT_V1, 0, 0, -1);
            addFrontQuad(vc, pose, -5.0F, -6.6F, 5.0F, -1.6F, -4.56F, FRONT_U0, FRONT_V0, FRONT_U1, FRONT_V1, 0, 0, 1);

            // 2. Right side temple arm & ear hook (outside right hat edge at x = -4.5)
            addArmBox(vc, pose, -4.95F, -4.85F, -4.65F, -4.48F, -4.15F, 1.75F, ARM_U0, ARM_V0, ARM_U1, ARM_V1);
            addArmBox(vc, pose, -4.95F, -4.15F, 0.95F, -4.48F, -2.95F, 1.75F, HOOK_U0, HOOK_V0, HOOK_U1, HOOK_V1);

            // 3. Left side temple arm & ear hook (outside left hat edge at x = +4.5)
            addArmBox(vc, pose, 4.48F, -4.85F, -4.65F, 4.95F, -4.15F, 1.75F, ARM_U0, ARM_V0, ARM_U1, ARM_V1);
            addArmBox(vc, pose, 4.48F, -4.15F, 0.95F, 4.95F, -2.95F, 1.75F, HOOK_U0, HOOK_V0, HOOK_U1, HOOK_V1);

            poseStack.popPose();
        }

        private static void addFrontQuad(
            VertexConsumer vc, PoseStack.Pose pose,
            float x0, float y0, float x1, float y1, float z,
            float u0, float v0, float u1, float v1,
            float nx, float ny, float nz
        ) {
            v(vc, pose, x0, y0, z, u0, v0, nx, ny, nz);
            v(vc, pose, x0, y1, z, u0, v1, nx, ny, nz);
            v(vc, pose, x1, y1, z, u1, v1, nx, ny, nz);
            v(vc, pose, x1, y0, z, u1, v0, nx, ny, nz);
        }

        private static void addArmBox(
            VertexConsumer vc, PoseStack.Pose pose,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float u0, float v0, float u1, float v1
        ) {
            // Outer X- face (right side of head) — u0 at front (z0) so blue-ice cuff meets the front hinge
            v(vc, pose, x0, y0, z0, u0, v0, -1, 0, 0);
            v(vc, pose, x0, y1, z0, u0, v1, -1, 0, 0);
            v(vc, pose, x0, y1, z1, u1, v1, -1, 0, 0);
            v(vc, pose, x0, y0, z1, u1, v0, -1, 0, 0);

            // Outer X+ face (left side of head)
            v(vc, pose, x1, y0, z1, u1, v0, 1, 0, 0);
            v(vc, pose, x1, y1, z1, u1, v1, 1, 0, 0);
            v(vc, pose, x1, y1, z0, u0, v1, 1, 0, 0);
            v(vc, pose, x1, y0, z0, u0, v0, 1, 0, 0);

            // Top face (y0, since -Y is up in head model space)
            v(vc, pose, x0, y0, z0, u0, v0, 0, -1, 0);
            v(vc, pose, x0, y0, z1, u1, v0, 0, -1, 0);
            v(vc, pose, x1, y0, z1, u1, v1, 0, -1, 0);
            v(vc, pose, x1, y0, z0, u0, v1, 0, -1, 0);

            // Bottom face (y1)
            v(vc, pose, x0, y1, z1, u1, v0, 0, 1, 0);
            v(vc, pose, x0, y1, z0, u0, v0, 0, 1, 0);
            v(vc, pose, x1, y1, z0, u0, v1, 0, 1, 0);
            v(vc, pose, x1, y1, z1, u1, v1, 0, 1, 0);

            // Front end cap (z0)
            v(vc, pose, x0, y0, z0, u0, v0, 0, 0, -1);
            v(vc, pose, x1, y0, z0, u0 + 0.03F, v0, 0, 0, -1);
            v(vc, pose, x1, y1, z0, u0 + 0.03F, v1, 0, 0, -1);
            v(vc, pose, x0, y1, z0, u0, v1, 0, 0, -1);

            // Back end cap (z1)
            v(vc, pose, x1, y0, z1, u1 - 0.03F, v0, 0, 0, 1);
            v(vc, pose, x0, y0, z1, u1, v0, 0, 0, 1);
            v(vc, pose, x0, y1, z1, u1, v1, 0, 0, 1);
            v(vc, pose, x1, y1, z1, u1 - 0.03F, v1, 0, 0, 1);
        }

        private static void v(
            VertexConsumer vc, PoseStack.Pose pose,
            float x, float y, float z,
            float u, float v,
            float nx, float ny, float nz
        ) {
            vc.addVertex(pose, x, y, z)
                .setColor(255, 255, 255, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, nx, ny, nz);
        }
    }
}
