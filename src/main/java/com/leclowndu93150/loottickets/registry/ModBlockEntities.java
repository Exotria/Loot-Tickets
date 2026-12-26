package com.leclowndu93150.loottickets.registry;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.block.EnchantmentCrucibleBlockEntity;
import com.leclowndu93150.loottickets.block.GlowSymbolMarkBlockEntity;
import com.leclowndu93150.loottickets.block.GlowTextMarkBlockEntity;
import com.leclowndu93150.loottickets.block.RedemptionCenterBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModBlockEntities {

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, LootTickets.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RedemptionCenterBlockEntity>> REDEMPTION_CENTER =
        BLOCK_ENTITIES.register("redemption_center", () ->
            BlockEntityType.Builder.of(
                RedemptionCenterBlockEntity::new,
                ModBlocks.REDEMPTION_CENTER.get()
            ).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EnchantmentCrucibleBlockEntity>> ENCHANTMENT_CRUCIBLE =
        BLOCK_ENTITIES.register("enchantment_crucible", () ->
            BlockEntityType.Builder.of(
                EnchantmentCrucibleBlockEntity::new,
                ModBlocks.ENCHANTMENT_CRUCIBLE.get()
            ).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GlowSymbolMarkBlockEntity>> GLOW_SYMBOL_MARK =
        BLOCK_ENTITIES.register("glow_symbol_mark", () ->
            BlockEntityType.Builder.of(
                GlowSymbolMarkBlockEntity::new,
                ModBlocks.GLOW_SYMBOL_MARK.get()
            ).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GlowTextMarkBlockEntity>> GLOW_TEXT_MARK =
        BLOCK_ENTITIES.register("glow_text_mark", () ->
            BlockEntityType.Builder.of(
                GlowTextMarkBlockEntity::new,
                ModBlocks.GLOW_TEXT_MARK.get()
            ).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.leclowndu93150.loottickets.block.TrashHopperBlockEntity>> TRASH_HOPPER =
        BLOCK_ENTITIES.register("trash_hopper", () ->
            BlockEntityType.Builder.of(
                com.leclowndu93150.loottickets.block.TrashHopperBlockEntity::new,
                ModBlocks.TRASH_HOPPER.get()
            ).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.leclowndu93150.loottickets.block.TicketPrinterBlockEntity>> TICKET_PRINTER =
        BLOCK_ENTITIES.register("ticket_printer", () ->
            BlockEntityType.Builder.of(
                com.leclowndu93150.loottickets.block.TicketPrinterBlockEntity::new,
                ModBlocks.TICKET_PRINTER.get()
            ).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.leclowndu93150.loottickets.block.FriendermanBoxBlockEntity>> FRIENDERMAN_BOX =
        BLOCK_ENTITIES.register("frienderman_box", () ->
            BlockEntityType.Builder.of(
                com.leclowndu93150.loottickets.block.FriendermanBoxBlockEntity::new,
                ModBlocks.FRIENDERMAN_BOX.get()
            ).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.leclowndu93150.loottickets.block.FriendermanChestBlockEntity>> FRIENDERMAN_CHEST =
        BLOCK_ENTITIES.register("frienderman_chest", () ->
            BlockEntityType.Builder.of(
                com.leclowndu93150.loottickets.block.FriendermanChestBlockEntity::new,
                ModBlocks.FRIENDERMAN_CHEST.get()
            ).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.leclowndu93150.loottickets.block.TentCoreBlockEntity>> TENT_CORE =
        BLOCK_ENTITIES.register("tent_core", () ->
            BlockEntityType.Builder.of(
                com.leclowndu93150.loottickets.block.TentCoreBlockEntity::new,
                ModBlocks.TENT_CORE.get()
            ).build(null)
        );
}
