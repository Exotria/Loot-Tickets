package com.leclowndu93150.loottickets.item;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.component.StructureBagData;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import com.leclowndu93150.loottickets.registry.ModItems;
import com.leclowndu93150.loottickets.structure.StructureBlockRegistry;
import com.leclowndu93150.loottickets.util.LootTableStructureResolver;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Redeemed from a structure's Chest Loot Ticket at the Prize Counter. Right-clicking unpacks
 * a weighted grab bag of building blocks actually used to construct that structure (with both
 * drop odds and stack sizes weighted by block frequency).
 */
public class StructureBlockBagItem extends Item {

    public StructureBlockBagItem(Properties properties) {
        super(properties);
    }

    public static ItemStack createForStructure(ResourceLocation structureId) {
        ItemStack stack = new ItemStack(ModItems.STRUCTURE_BLOCK_BAG.get());
        if (structureId != null) {
            stack.set(ModDataComponents.STRUCTURE_BAG_DATA.get(), new StructureBagData(structureId));
        }
        return stack;
    }

    @Override
    public Component getName(ItemStack stack) {
        StructureBagData data = stack.get(ModDataComponents.STRUCTURE_BAG_DATA.get());
        if (data != null) {
            String pretty = LootTableStructureResolver.formatStructureName(data.structureId());
            return Component.translatable("item.loottickets.structure_block_bag.named", pretty);
        }
        return super.getName(stack);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        StructureBagData data = stack.get(ModDataComponents.STRUCTURE_BAG_DATA.get());
        if (data == null) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide) {
            int totalBlocks = Math.max(8, Math.min(128, Config.structureBagBlockCount));
            List<ItemStack> rolled = StructureBlockRegistry.rollBlocks(data.structureId(), level.getRandom(), totalBlocks);
            if (rolled.isEmpty()) {
                player.displayClientMessage(
                    Component.translatable("message.loottickets.structure_block_bag.empty")
                        .withStyle(ChatFormatting.YELLOW),
                    true
                );
                return InteractionResultHolder.fail(stack);
            }
            for (ItemStack reward : rolled) {
                if (!player.getInventory().add(reward)) {
                    player.drop(reward, false);
                }
            }
            stack.consume(1, player);
            level.playSound(null, player.blockPosition(), SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.PLAYERS, 0.9F, 1.05F);
            level.playSound(null, player.blockPosition(), SoundEvents.STONE_PLACE, SoundSource.PLAYERS, 0.65F, 1.1F);

            String pretty = LootTableStructureResolver.formatStructureName(data.structureId());
            player.displayClientMessage(
                Component.translatable("message.loottickets.structure_block_bag.opened", pretty)
                    .withStyle(ChatFormatting.GREEN),
                true
            );
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        StructureBagData data = stack.get(ModDataComponents.STRUCTURE_BAG_DATA.get());
        if (data != null) {
            tooltipComponents.add(Component.translatable("item.loottickets.structure_block_bag.tooltip")
                .withStyle(ChatFormatting.AQUA));
            tooltipComponents.add(Component.translatable(
                "item.loottickets.structure_block_bag.structure",
                LootTableStructureResolver.formatStructureName(data.structureId())
            ).withStyle(ChatFormatting.GOLD));
        } else {
            tooltipComponents.add(Component.translatable("item.loottickets.structure_block_bag.generic_tooltip")
                .withStyle(ChatFormatting.GRAY));
        }
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
