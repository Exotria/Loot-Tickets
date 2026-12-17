package com.leclowndu93150.loottickets.registry;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.block.EnchantmentCrucibleBlock;
import com.leclowndu93150.loottickets.block.GlowSymbolMarkBlock;
import com.leclowndu93150.loottickets.block.GlowTextMarkBlock;
import com.leclowndu93150.loottickets.block.GlowberrySplotchBlock;
import com.leclowndu93150.loottickets.block.RedemptionCenterBlock;
import com.leclowndu93150.loottickets.block.WebshaftBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

public class ModBlocks {

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(LootTickets.MODID);

    public static final DeferredBlock<RedemptionCenterBlock> REDEMPTION_CENTER = BLOCKS.register(
        "redemption_center",
        () -> new RedemptionCenterBlock(BlockBehaviour.Properties.of()
            .strength(2.5F)
            .sound(SoundType.WOOD)
            .requiresCorrectToolForDrops())
    );

    public static final DeferredItem<BlockItem> REDEMPTION_CENTER_ITEM = ModItems.ITEMS.register(
        "redemption_center",
        () -> new BlockItem(REDEMPTION_CENTER.get(), new Item.Properties())
    );

    public static final DeferredBlock<GlowberrySplotchBlock> GLOWBERRY_SPLOTCH = BLOCKS.register(
        "glowberry_splotch",
        () -> new GlowberrySplotchBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_ORANGE)
            .replaceable()
            .noCollission()
            .instabreak()
            .sound(SoundType.CAVE_VINES)
            .lightLevel(GlowberrySplotchBlock.emission(14))
            .noLootTable()
            .pushReaction(PushReaction.DESTROY))
    );

    public static final DeferredBlock<GlowSymbolMarkBlock> GLOW_SYMBOL_MARK = BLOCKS.register(
        "glow_symbol_mark",
        () -> new GlowSymbolMarkBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_YELLOW)
            .replaceable()
            .noCollission()
            .noOcclusion()
            .instabreak()
            .sound(SoundType.CAVE_VINES)
            .lightLevel(state -> 15)
            .noLootTable()
            .pushReaction(PushReaction.DESTROY))
    );

    public static final DeferredBlock<GlowTextMarkBlock> GLOW_TEXT_MARK = BLOCKS.register(
        "glow_text_mark",
        () -> new GlowTextMarkBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_YELLOW)
            .replaceable()
            .noCollission()
            .noOcclusion()
            .instabreak()
            .sound(SoundType.CAVE_VINES)
            .lightLevel(state -> 15)
            .noLootTable()
            .pushReaction(PushReaction.DESTROY))
    );

    public static final DeferredBlock<WebshaftBlock> WEBSHAFT = BLOCKS.register(
        "webshaft",
        () -> new WebshaftBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.WOOL)
            .noOcclusion()
            .dynamicShape()
            .strength(0.05F)
            .sound(SoundType.COBWEB)
            .noLootTable()
            .pushReaction(PushReaction.DESTROY))
    );

    public static final DeferredBlock<EnchantmentCrucibleBlock> ENCHANTMENT_CRUCIBLE = BLOCKS.register(
        "enchantment_crucible",
        () -> new EnchantmentCrucibleBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.5F, 6.0F)
            .requiresCorrectToolForDrops()
            .sound(SoundType.NETHERITE_BLOCK)
            .noOcclusion()
            .lightLevel(EnchantmentCrucibleBlock.lightEmission()))
    );

    public static final DeferredItem<BlockItem> ENCHANTMENT_CRUCIBLE_ITEM = ModItems.ITEMS.register(
        "enchantment_crucible",
        () -> new BlockItem(ENCHANTMENT_CRUCIBLE.get(), new Item.Properties().rarity(Rarity.EPIC)) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
                tooltipComponents.add(Component.translatable("block.loottickets.enchantment_crucible.flavor")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
                tooltipComponents.add(Component.translatable(
                        "block.loottickets.enchantment_crucible.tooltip",
                        com.leclowndu93150.loottickets.network.ClientPrizeTradeCache.getCrucibleLevelsPerBatch()
                    )
                    .withStyle(ChatFormatting.AQUA));
                tooltipComponents.add(Component.translatable("block.loottickets.enchantment_crucible.tooltip_hopper")
                    .withStyle(ChatFormatting.GRAY));
                super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
            }
        }
    );
}
