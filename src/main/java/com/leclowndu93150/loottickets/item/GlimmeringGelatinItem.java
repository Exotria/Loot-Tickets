package com.leclowndu93150.loottickets.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Magical gelatin distilled from melted enchantments in an Enchantment Crucible.
 * Can be shapelessly crafted with any Loot Ticket or Spawner Ticket to duplicate it,
 * or used as a rare endgame crafting ingredient.
 */
public class GlimmeringGelatinItem extends Item {

    public GlimmeringGelatinItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("item.loottickets.glimmering_gelatin.flavor")
            .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        tooltipComponents.add(Component.translatable("item.loottickets.glimmering_gelatin.tooltip")
            .withStyle(ChatFormatting.AQUA));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
