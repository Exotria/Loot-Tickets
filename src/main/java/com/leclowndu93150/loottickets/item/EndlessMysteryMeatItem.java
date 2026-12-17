package com.leclowndu93150.loottickets.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Endless Can of Mystery Meat.
 * Functions identically to eating Rotten Flesh (nutrition, saturation, 80% Hunger chance),
 * except the can is never consumed when eaten.
 */
public class EndlessMysteryMeatItem extends Item {

    public EndlessMysteryMeatItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity livingEntity) {
        FoodProperties food = stack.getFoodProperties(livingEntity);
        if (food != null) {
            // Eat a throwaway copy so all vanilla eating effects, sounds, stats, and advancements fire
            // without ever consuming the can itself.
            livingEntity.eat(level, stack.copy(), food);
        }
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("item.loottickets.endless_mystery_meat.flavor")
            .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        tooltipComponents.add(Component.translatable("item.loottickets.endless_mystery_meat.tooltip")
            .withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
