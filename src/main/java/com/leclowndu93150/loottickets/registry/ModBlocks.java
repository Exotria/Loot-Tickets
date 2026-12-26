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

    public static final DeferredBlock<com.leclowndu93150.loottickets.block.TrailFlagBlock> TRAIL_FLAG = BLOCKS.register(
        "trail_flag",
        () -> new com.leclowndu93150.loottickets.block.TrailFlagBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_CYAN)
            .noCollission()
            .noOcclusion()
            .instabreak()
            .sound(SoundType.WOOD)
            .lightLevel(state -> 14)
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
                tooltipComponents.add(Component.translatable(
                        "block.loottickets.enchantment_crucible.tooltip_curses",
                        com.leclowndu93150.loottickets.network.ClientPrizeTradeCache.getCrucibleCursesPerBatch()
                    )
                    .withStyle(ChatFormatting.DARK_PURPLE));
                tooltipComponents.add(Component.translatable("block.loottickets.enchantment_crucible.tooltip_hopper")
                    .withStyle(ChatFormatting.GRAY));
                super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
            }
        }
    );

    public static final DeferredBlock<com.leclowndu93150.loottickets.block.PrizeCounterBlock> PRIZE_COUNTER = BLOCKS.register(
        "prize_counter",
        () -> new com.leclowndu93150.loottickets.block.PrizeCounterBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_RED)
            .strength(2.5F)
            .sound(SoundType.WOOD)
            .requiresCorrectToolForDrops())
    );

    public static final DeferredItem<BlockItem> PRIZE_COUNTER_ITEM = ModItems.ITEMS.register(
        "prize_counter",
        () -> new BlockItem(PRIZE_COUNTER.get(), new Item.Properties()) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
                tooltipComponents.add(Component.translatable("block.loottickets.prize_counter.tooltip")
                    .withStyle(ChatFormatting.GRAY));
                super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
            }
        }
    );

    public static final DeferredBlock<com.leclowndu93150.loottickets.block.TrashHopperBlock> TRASH_HOPPER = BLOCKS.register(
        "trash_hopper",
        () -> new com.leclowndu93150.loottickets.block.TrashHopperBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.0F, 4.8F)
            .sound(SoundType.METAL)
            .requiresCorrectToolForDrops()
            .noOcclusion())
    );

    public static final DeferredItem<BlockItem> TRASH_HOPPER_ITEM = ModItems.ITEMS.register(
        "trash_hopper",
        () -> new BlockItem(TRASH_HOPPER.get(), new Item.Properties()) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
                tooltipComponents.add(Component.translatable("block.loottickets.trash_hopper.tooltip")
                    .withStyle(ChatFormatting.GRAY));
                super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
            }
        }
    );

    public static final DeferredBlock<com.leclowndu93150.loottickets.block.LootCatalogBlock> LOOT_CATALOG = BLOCKS.register(
        "loot_catalog",
        () -> new com.leclowndu93150.loottickets.block.LootCatalogBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.WOOD)
            .strength(2.5F)
            .sound(SoundType.WOOD)
            .noOcclusion())
    );

    public static final DeferredItem<BlockItem> LOOT_CATALOG_ITEM = ModItems.ITEMS.register(
        "loot_catalog",
        () -> new BlockItem(LOOT_CATALOG.get(), new Item.Properties()) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
                tooltipComponents.add(Component.translatable("block.loottickets.loot_catalog.tooltip")
                    .withStyle(ChatFormatting.GRAY));
                super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
            }
        }
    );

    public static final DeferredBlock<com.leclowndu93150.loottickets.block.TicketPrinterBlock> TICKET_PRINTER = BLOCKS.register(
        "ticket_printer",
        () -> new com.leclowndu93150.loottickets.block.TicketPrinterBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.5F, 6.0F)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .lightLevel(state -> state.getValue(com.leclowndu93150.loottickets.block.TicketPrinterBlock.PRINTING) ? 7 : 0))
    );

    public static final DeferredItem<BlockItem> TICKET_PRINTER_ITEM = ModItems.ITEMS.register(
        "ticket_printer",
        () -> new BlockItem(TICKET_PRINTER.get(), new Item.Properties().rarity(Rarity.RARE)) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
                tooltipComponents.add(Component.translatable("block.loottickets.ticket_printer.tooltip")
                    .withStyle(ChatFormatting.AQUA));
                tooltipComponents.add(Component.translatable("block.loottickets.ticket_printer.tooltip_hopper")
                    .withStyle(ChatFormatting.GRAY));
                super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
            }
        }
    );

    public static final DeferredBlock<com.leclowndu93150.loottickets.block.DimensionalTrophyBlock> OVERWORLD_TROPHY = BLOCKS.register(
        "overworld_trophy",
        () -> new com.leclowndu93150.loottickets.block.DimensionalTrophyBlock(
            com.leclowndu93150.loottickets.block.DimensionalTrophyBlock.Theme.OVERWORLD,
            BlockBehaviour.Properties.of()
                .mapColor(MapColor.EMERALD)
                .strength(2.5F, 6.0F)
                .sound(SoundType.METAL)
                .noOcclusion()
                .lightLevel(s -> 7)
        )
    );

    public static final DeferredItem<BlockItem> OVERWORLD_TROPHY_ITEM = ModItems.ITEMS.register(
        "overworld_trophy",
        () -> new BlockItem(OVERWORLD_TROPHY.get(), new Item.Properties().rarity(Rarity.EPIC).stacksTo(1)) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
                tooltipComponents.add(Component.translatable("block.loottickets.overworld_trophy.tooltip")
                    .withStyle(ChatFormatting.GREEN, ChatFormatting.ITALIC));
                super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
            }
        }
    );

    public static final DeferredBlock<com.leclowndu93150.loottickets.block.DimensionalTrophyBlock> NETHER_TROPHY = BLOCKS.register(
        "nether_trophy",
        () -> new com.leclowndu93150.loottickets.block.DimensionalTrophyBlock(
            com.leclowndu93150.loottickets.block.DimensionalTrophyBlock.Theme.NETHER,
            BlockBehaviour.Properties.of()
                .mapColor(MapColor.GOLD)
                .strength(2.5F, 6.0F)
                .sound(SoundType.METAL)
                .noOcclusion()
                .lightLevel(s -> 7)
        )
    );

    public static final DeferredItem<BlockItem> NETHER_TROPHY_ITEM = ModItems.ITEMS.register(
        "nether_trophy",
        () -> new BlockItem(NETHER_TROPHY.get(), new Item.Properties().rarity(Rarity.EPIC).stacksTo(1)) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
                tooltipComponents.add(Component.translatable("block.loottickets.nether_trophy.tooltip")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
                super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
            }
        }
    );

    public static final DeferredBlock<com.leclowndu93150.loottickets.block.DimensionalTrophyBlock> END_TROPHY = BLOCKS.register(
        "end_trophy",
        () -> new com.leclowndu93150.loottickets.block.DimensionalTrophyBlock(
            com.leclowndu93150.loottickets.block.DimensionalTrophyBlock.Theme.END,
            BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_PURPLE)
                .strength(2.5F, 6.0F)
                .sound(SoundType.METAL)
                .noOcclusion()
                .lightLevel(s -> 7)
        )
    );

    public static final DeferredItem<BlockItem> END_TROPHY_ITEM = ModItems.ITEMS.register(
        "end_trophy",
        () -> new BlockItem(END_TROPHY.get(), new Item.Properties().rarity(Rarity.EPIC).stacksTo(1)) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
                tooltipComponents.add(Component.translatable("block.loottickets.end_trophy.tooltip")
                    .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
                super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
            }
        }
    );

    public static final DeferredBlock<com.leclowndu93150.loottickets.block.DimensionalTrophyBlock> MODDED_DIMENSION_TROPHY = BLOCKS.register(
        "modded_dimension_trophy",
        () -> new com.leclowndu93150.loottickets.block.DimensionalTrophyBlock(
            com.leclowndu93150.loottickets.block.DimensionalTrophyBlock.Theme.MODDED,
            BlockBehaviour.Properties.of()
                .mapColor(MapColor.DIAMOND)
                .strength(2.5F, 6.0F)
                .sound(SoundType.METAL)
                .noOcclusion()
                .lightLevel(s -> 7)
        )
    );

    public static final DeferredItem<BlockItem> MODDED_DIMENSION_TROPHY_ITEM = ModItems.ITEMS.register(
        "modded_dimension_trophy",
        () -> new BlockItem(MODDED_DIMENSION_TROPHY.get(), new Item.Properties().rarity(Rarity.EPIC).stacksTo(1)) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
                tooltipComponents.add(Component.translatable("block.loottickets.modded_dimension_trophy.tooltip")
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
                super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
            }
        }
    );

    public static final DeferredBlock<com.leclowndu93150.loottickets.block.BallooniumBlock> BALLOONIUM = BLOCKS.register(
        "balloonium",
        () -> new com.leclowndu93150.loottickets.block.BallooniumBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_RED)
            .strength(0.35F)
            .sound(SoundType.WOOL))
    );

    public static final DeferredItem<BlockItem> BALLOONIUM_ITEM = ModItems.ITEMS.register(
        "balloonium",
        () -> new BlockItem(BALLOONIUM.get(), new Item.Properties().rarity(Rarity.UNCOMMON)) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
                tooltipComponents.add(Component.translatable("block.loottickets.balloonium.tooltip")
                    .withStyle(ChatFormatting.RED));
                super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
            }
        }
    );

    public static final DeferredBlock<com.leclowndu93150.loottickets.block.FriendermanBoxBlock> FRIENDERMAN_BOX = BLOCKS.register(
        "frienderman_box",
        () -> new com.leclowndu93150.loottickets.block.FriendermanBoxBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_PURPLE)
            .strength(2.0F)
            .sound(SoundType.WOOD)
            .noOcclusion())
    );

    public static final DeferredItem<BlockItem> FRIENDERMAN_BOX_ITEM = ModItems.ITEMS.register(
        "frienderman_box",
        () -> new BlockItem(FRIENDERMAN_BOX.get(), new Item.Properties().rarity(Rarity.RARE).stacksTo(16)) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
                tooltipComponents.add(Component.translatable("block.loottickets.frienderman_box.tooltip")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
                tooltipComponents.add(Component.translatable("block.loottickets.frienderman_box.flavor")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
                super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
            }
        }
    );

    public static final DeferredBlock<com.leclowndu93150.loottickets.block.FriendermanChestBlock> FRIENDERMAN_CHEST = BLOCKS.register(
        "frienderman_chest",
        () -> new com.leclowndu93150.loottickets.block.FriendermanChestBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_PURPLE)
            .strength(2.5F)
            .sound(SoundType.WOOD)
            .noOcclusion())
    );

    public static final DeferredItem<BlockItem> FRIENDERMAN_CHEST_ITEM = ModItems.ITEMS.register(
        "frienderman_chest",
        () -> new BlockItem(FRIENDERMAN_CHEST.get(), new Item.Properties().rarity(Rarity.RARE)) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
                tooltipComponents.add(Component.translatable("block.loottickets.frienderman_chest.tooltip")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
                super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
            }
        }
    );

    public static final DeferredBlock<com.leclowndu93150.loottickets.block.TentCoreBlock> TENT_CORE = BLOCKS.register(
        "tent_core",
        () -> new com.leclowndu93150.loottickets.block.TentCoreBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_ORANGE)
            .strength(0.6F)
            .sound(SoundType.WOOL)
            .noOcclusion()
            .dynamicShape()
            .isSuffocating((state, level, pos) -> false)
            .isViewBlocking((state, level, pos) -> false)
            .noLootTable())
    );

    public static final DeferredBlock<com.leclowndu93150.loottickets.block.TentPartBlock> TENT_PART = BLOCKS.register(
        "tent_part",
        () -> new com.leclowndu93150.loottickets.block.TentPartBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.TERRACOTTA_ORANGE)
            .strength(0.6F)
            .sound(SoundType.WOOL)
            .noOcclusion()
            .dynamicShape()
            .isSuffocating((state, level, pos) -> false)
            .isViewBlocking((state, level, pos) -> false)
            .noLootTable()
            .lightLevel(state -> switch (state.getValue(com.leclowndu93150.loottickets.block.TentPartBlock.ROLE)) {
                case CORNER_BR_LANTERN -> 15;
                case FURNACE_LIT -> 13;
                default -> 0;
            }))
    );
}
