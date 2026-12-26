package com.leclowndu93150.loottickets.registry;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.block.RedemptionCenterBlockEntity;
import com.leclowndu93150.loottickets.block.RedemptionCenterMenu;
import com.leclowndu93150.loottickets.item.container.TicketBagMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModMenuTypes {

    public static final DeferredRegister<MenuType<?>> MENUS =
        DeferredRegister.create(Registries.MENU, LootTickets.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<RedemptionCenterMenu>> REDEMPTION_CENTER_MENU =
        MENUS.register("redemption_center_menu", () ->
            IMenuTypeExtension.create((containerId, playerInventory, data) -> {
                BlockPos pos = data.readBlockPos();
                Level level = playerInventory.player.level();
                if (level.getBlockEntity(pos) instanceof RedemptionCenterBlockEntity blockEntity) {
                    return new RedemptionCenterMenu(containerId, playerInventory, blockEntity);
                }
                return new RedemptionCenterMenu(containerId, playerInventory);
            })
        );

    public static final DeferredHolder<MenuType<?>, MenuType<TicketBagMenu>> TICKET_BAG_MENU =
        MENUS.register("ticket_bag_menu", () ->
            IMenuTypeExtension.create((containerId, playerInventory, data) -> {
                int slotIndex = data.readInt();
                return new TicketBagMenu(containerId, playerInventory, slotIndex);
            })
        );

    public static final DeferredHolder<MenuType<?>, MenuType<com.leclowndu93150.loottickets.block.PrizeCounterMenu>> PRIZE_COUNTER_MENU =
        MENUS.register("prize_counter_menu", () ->
            IMenuTypeExtension.create((containerId, playerInventory, data) -> {
                BlockPos pos = data.readBlockPos();
                Level level = playerInventory.player.level();
                return new com.leclowndu93150.loottickets.block.PrizeCounterMenu(
                    containerId,
                    playerInventory,
                    net.minecraft.world.inventory.ContainerLevelAccess.create(level, pos)
                );
            })
        );

    public static final DeferredHolder<MenuType<?>, MenuType<com.leclowndu93150.loottickets.block.TrashHopperMenu>> TRASH_HOPPER_MENU =
        MENUS.register("trash_hopper_menu", () ->
            IMenuTypeExtension.create((containerId, playerInventory, data) -> {
                BlockPos pos = data.readBlockPos();
                Level level = playerInventory.player.level();
                if (level.getBlockEntity(pos) instanceof com.leclowndu93150.loottickets.block.TrashHopperBlockEntity hopper) {
                    return new com.leclowndu93150.loottickets.block.TrashHopperMenu(
                        containerId, playerInventory, hopper, hopper.getFilterContainer()
                    );
                }
                return new com.leclowndu93150.loottickets.block.TrashHopperMenu(containerId, playerInventory);
            })
        );

    public static final DeferredHolder<MenuType<?>, MenuType<com.leclowndu93150.loottickets.block.LootCatalogMenu>> LOOT_CATALOG_MENU =
        MENUS.register("loot_catalog_menu", () ->
            IMenuTypeExtension.create((containerId, playerInventory, data) -> {
                BlockPos pos = data.readBlockPos();
                Level level = playerInventory.player.level();
                return new com.leclowndu93150.loottickets.block.LootCatalogMenu(
                    containerId,
                    playerInventory,
                    net.minecraft.world.inventory.ContainerLevelAccess.create(level, pos)
                );
            })
        );

    public static final DeferredHolder<MenuType<?>, MenuType<com.leclowndu93150.loottickets.block.TicketPrinterMenu>> TICKET_PRINTER_MENU =
        MENUS.register("ticket_printer_menu", () ->
            IMenuTypeExtension.create((containerId, playerInventory, data) -> {
                BlockPos pos = data.readBlockPos();
                Level level = playerInventory.player.level();
                if (level.getBlockEntity(pos) instanceof com.leclowndu93150.loottickets.block.TicketPrinterBlockEntity printer) {
                    return new com.leclowndu93150.loottickets.block.TicketPrinterMenu(
                        containerId, playerInventory, printer, printer.getDataAccess()
                    );
                }
                return new com.leclowndu93150.loottickets.block.TicketPrinterMenu(containerId, playerInventory);
            })
        );

    public static final DeferredHolder<MenuType<?>, MenuType<com.leclowndu93150.loottickets.block.FriendermanBoxMenu>> FRIENDERMAN_BOX_MENU =
        MENUS.register("frienderman_box_menu", () ->
            IMenuTypeExtension.create((containerId, playerInventory, data) -> {
                BlockPos pos = data.readBlockPos();
                Level level = playerInventory.player.level();
                if (level.getBlockEntity(pos) instanceof com.leclowndu93150.loottickets.block.FriendermanBoxBlockEntity be) {
                    return new com.leclowndu93150.loottickets.block.FriendermanBoxMenu(containerId, playerInventory, be);
                }
                return new com.leclowndu93150.loottickets.block.FriendermanBoxMenu(containerId, playerInventory);
            })
        );
}
