package com.leclowndu93150.loottickets.mixin;

import com.leclowndu93150.loottickets.item.UnchartedMapItem;
import com.leclowndu93150.loottickets.util.LazyMapContext;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.ExplorationMapFunction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ExplorationMapFunction.class)
public class ExplorationMapFunctionMixin {

    @Shadow @Final private TagKey<Structure> destination;
    @Shadow @Final private Holder<MapDecorationType> mapDecoration;
    @Shadow @Final private byte zoom;
    @Shadow @Final private int searchRadius;
    @Shadow @Final private boolean skipKnownStructures;

    @Inject(method = "run", at = @At("HEAD"), cancellable = true)
    private void loottickets$deferMapGeneration(ItemStack stack, LootContext context, CallbackInfoReturnable<ItemStack> cir) {
        if (!LazyMapContext.isActive() || !stack.is(Items.MAP)) {
            return;
        }
        ResourceLocation decorationId = this.mapDecoration.unwrapKey()
            .map(ResourceKey::location)
            .orElse(ResourceLocation.withDefaultNamespace("red_x"));
        ItemStack placeholder = UnchartedMapItem.create(
            this.destination.location(),
            decorationId,
            this.zoom,
            this.searchRadius,
            this.skipKnownStructures
        );
        Component itemName = stack.get(DataComponents.ITEM_NAME);
        if (itemName != null) {
            placeholder.set(DataComponents.ITEM_NAME, itemName);
        }
        Component customName = stack.get(DataComponents.CUSTOM_NAME);
        if (customName != null) {
            placeholder.set(DataComponents.CUSTOM_NAME, customName);
        }
        cir.setReturnValue(placeholder);
    }
}
