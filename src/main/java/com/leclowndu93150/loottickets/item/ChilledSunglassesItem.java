package com.leclowndu93150.loottickets.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public class ChilledSunglassesItem extends Item {

    public ChilledSunglassesItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("item.loottickets.chilled_sunglasses.tooltip")
            .withStyle(ChatFormatting.AQUA));
        tooltipComponents.add(Component.translatable("item.loottickets.chilled_sunglasses.flavor")
            .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
