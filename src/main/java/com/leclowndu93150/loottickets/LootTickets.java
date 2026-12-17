package com.leclowndu93150.loottickets;

import com.leclowndu93150.loottickets.block.RedemptionCenterScreen;
import com.leclowndu93150.loottickets.client.SilklineSpiderRenderer;
import com.leclowndu93150.loottickets.event.CuriosClientHelper;
import com.leclowndu93150.loottickets.event.CuriosHelper;
import com.leclowndu93150.loottickets.item.container.TicketBagScreen;
import com.leclowndu93150.loottickets.component.LootTicketData;
import com.leclowndu93150.loottickets.component.SpawnerTicketData;
import com.leclowndu93150.loottickets.item.LootTicketItem;
import com.leclowndu93150.loottickets.item.SpawnerTicketItem;
import com.leclowndu93150.loottickets.registry.*;
import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import com.leclowndu93150.loottickets.util.LootTableStructureResolver;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;
import org.slf4j.Logger;

@Mod(LootTickets.MODID)
public class LootTickets {
    public static final String MODID = "loottickets";
    public static final Logger LOGGER = LogUtils.getLogger();

    public LootTickets(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::registerCapabilities);

        ModDataComponents.DATA_COMPONENTS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModBlocks.BLOCKS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModMenuTypes.MENUS.register(modEventBus);
        ModRecipeSerializers.RECIPE_SERIALIZERS.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);

        NeoForge.EVENT_BUS.register(this);

        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    private void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
            Capabilities.ItemHandler.BLOCK,
            ModBlockEntities.REDEMPTION_CENTER.get(),
            (blockEntity, side) -> new SidedInvWrapper(blockEntity, side)
        );
        event.registerBlockEntity(
            Capabilities.ItemHandler.BLOCK,
            ModBlockEntities.ENCHANTMENT_CRUCIBLE.get(),
            (blockEntity, side) -> side == null ? null : new SidedInvWrapper(blockEntity, side)
        );
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        LOGGER.info("Loot Tickets mod initialized!");
        if (ModList.get().isLoaded("curios")) {
            event.enqueueWork(CuriosHelper::registerCurios);
        }
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        LOGGER.info("Loot Tickets: Server starting");
    }

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        LootTableStructureResolver.startScanAsync(event.getServer());
    }

    @SubscribeEvent
    public void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            LootTableStructureResolver.startScanAsync(event.getPlayerList().getServer());
        }
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        LootTableStructureResolver.clear();
    }

    @EventBusSubscriber(modid = MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ClientModEvents {
        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            LOGGER.info("Loot Tickets: Client setup");
            if (ModList.get().isLoaded("curios")) {
                event.enqueueWork(CuriosClientHelper::registerRenderers);
            }
        }

        @SubscribeEvent
        public static void registerScreens(RegisterMenuScreensEvent event) {
            event.register(ModMenuTypes.REDEMPTION_CENTER_MENU.get(), RedemptionCenterScreen::new);
            event.register(ModMenuTypes.TICKET_BAG_MENU.get(), TicketBagScreen::new);
        }

        @SubscribeEvent
        public static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(ModEntities.SILKLINE_SPIDER.get(), SilklineSpiderRenderer::new);
        }

        @SubscribeEvent
        public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
            event.register((stack, tintIndex) -> {
                if (tintIndex == 1) {
                    LootTicketData data = stack.get(ModDataComponents.LOOT_TICKET_DATA.get());
                    if (data != null) {
                        return LootTicketItem.getColorForLootTable(data.lootTable());
                    }
                    return 0xFFFFFFFF;
                }
                return -1;
            }, ModItems.LOOT_TICKET.get());

            event.register((stack, tintIndex) -> {
                if (tintIndex == 1 || tintIndex == 2) {
                    SpawnerTicketData data = stack.get(ModDataComponents.SPAWNER_TICKET_DATA.get());
                    if (data != null) {
                        return tintIndex == 1
                            ? SpawnerTicketItem.getPrimaryColor(data.entityType())
                            : SpawnerTicketItem.getSecondaryColor(data.entityType());
                    }
                    return tintIndex == 1 ? 0xFF5CE1E6 : 0xFFFFB74D;
                }
                return -1;
            }, ModItems.SPAWNER_TICKET.get());
        }
    }
}
