package com.leclowndu93150.loottickets.event;

import com.leclowndu93150.loottickets.client.SunglassesWornRenderer;
import com.leclowndu93150.loottickets.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;
import top.theillusivec4.curios.api.client.ICurioRenderer;

@OnlyIn(Dist.CLIENT)
public class CuriosClientHelper {

    public static void registerRenderers() {
        CuriosRendererRegistry.register(ModItems.CHILLED_SUNGLASSES.get(), ChilledSunglassesRenderer::new);
    }

    private static class ChilledSunglassesRenderer implements ICurioRenderer {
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
            if (renderLayerParent.getModel() instanceof HumanoidModel<?> humanoidModel) {
                SunglassesWornRenderer.renderOnHead(humanoidModel, poseStack, renderTypeBuffer);
            }
        }
    }
}
