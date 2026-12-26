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
        ModAttachments.ATTACHMENT_TYPES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModBlocks.BLOCKS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModSounds.SOUND_EVENTS.register(modEventBus);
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
        event.registerBlockEntity(
            Capabilities.ItemHandler.BLOCK,
            ModBlockEntities.TRASH_HOPPER.get(),
            (blockEntity, side) -> blockEntity.createItemHandler()
        );
        event.registerBlockEntity(
            Capabilities.ItemHandler.BLOCK,
            ModBlockEntities.TICKET_PRINTER.get(),
            (blockEntity, side) -> new SidedInvWrapper(blockEntity, side)
        );
        event.registerBlockEntity(
            Capabilities.ItemHandler.BLOCK,
            ModBlockEntities.FRIENDERMAN_BOX.get(),
            (blockEntity, side) -> new SidedInvWrapper(blockEntity, side)
        );
        event.registerBlockEntity(
            Capabilities.ItemHandler.BLOCK,
            ModBlockEntities.FRIENDERMAN_CHEST.get(),
            (blockEntity, side) -> new SidedInvWrapper(blockEntity, side)
        );
        event.registerBlockEntity(
            Capabilities.ItemHandler.BLOCK,
            ModBlockEntities.TENT_CORE.get(),
            (blockEntity, side) -> new SidedInvWrapper(blockEntity, side)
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
        com.leclowndu93150.loottickets.catalog.DimensionCatalogRegistry.rebuild(event.getServer());
        LootTableStructureResolver.startScanAsync(event.getServer());
        com.leclowndu93150.loottickets.structure.StructureBlockRegistry.startScanAsync(event.getServer());
    }

    @SubscribeEvent
    public void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            var server = event.getPlayerList().getServer();
            com.leclowndu93150.loottickets.catalog.DimensionCatalogRegistry.rebuild(server);
            com.leclowndu93150.loottickets.network.ModNetworking.syncCatalogToAll(server);
            LootTableStructureResolver.startScanAsync(server);
            com.leclowndu93150.loottickets.structure.StructureBlockRegistry.startScanAsync(server);
        }
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        LootTableStructureResolver.clear();
        com.leclowndu93150.loottickets.structure.StructureBlockRegistry.clear();
        com.leclowndu93150.loottickets.catalog.DimensionCatalogRegistry.clear();
    }

    @EventBusSubscriber(modid = MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ClientModEvents {
        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            LOGGER.info("Loot Tickets: Client setup");
            event.enqueueWork(() -> {
                if (ModList.get().isLoaded("curios")) {
                    CuriosClientHelper.registerRenderers();
                }
                net.minecraft.client.renderer.item.ItemProperties.register(
                    ModItems.TICKET_EXTRACTOR.get(),
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(MODID, "wand_mode"),
                    (stack, level, entity, seed) ->
                        (float) com.leclowndu93150.loottickets.item.TicketExtractorItem
                            .getUpgrades(stack).activeMode().ordinal()
                );
            });
        }

        @SubscribeEvent
        public static void registerScreens(RegisterMenuScreensEvent event) {
            event.register(ModMenuTypes.REDEMPTION_CENTER_MENU.get(), RedemptionCenterScreen::new);
            event.register(ModMenuTypes.TICKET_BAG_MENU.get(), TicketBagScreen::new);
            event.register(ModMenuTypes.PRIZE_COUNTER_MENU.get(), com.leclowndu93150.loottickets.block.PrizeCounterScreen::new);
            event.register(ModMenuTypes.TRASH_HOPPER_MENU.get(), com.leclowndu93150.loottickets.block.TrashHopperScreen::new);
            event.register(ModMenuTypes.LOOT_CATALOG_MENU.get(), com.leclowndu93150.loottickets.block.LootCatalogScreen::new);
            event.register(ModMenuTypes.TICKET_PRINTER_MENU.get(), com.leclowndu93150.loottickets.block.TicketPrinterScreen::new);
            event.register(ModMenuTypes.FRIENDERMAN_BOX_MENU.get(), com.leclowndu93150.loottickets.block.FriendermanBoxScreen::new);
        }

        @SubscribeEvent
        public static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(ModEntities.SILKLINE_SPIDER.get(), SilklineSpiderRenderer::new);
            event.registerEntityRenderer(ModEntities.RISING_BALLOONIUM.get(), com.leclowndu93150.loottickets.client.RisingBallooniumRenderer::new);
            event.registerEntityRenderer(ModEntities.THROWN_SPLASH_MILK.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
            event.registerEntityRenderer(ModEntities.FRIENDERMAN.get(), com.leclowndu93150.loottickets.client.FriendermanRenderer::new);
            // Only Text marks use a BlockEntityRenderer; Symbol marks are 100% chunk-baked via GlowSymbolBakedModel!
            event.registerBlockEntityRenderer(
                ModBlockEntities.GLOW_TEXT_MARK.get(),
                com.leclowndu93150.loottickets.client.GlowTextMarkBlockEntityRenderer::new
            );
            event.registerBlockEntityRenderer(
                ModBlockEntities.FRIENDERMAN_BOX.get(),
                com.leclowndu93150.loottickets.client.FriendermanBoxRenderer::new
            );
            event.registerBlockEntityRenderer(
                ModBlockEntities.FRIENDERMAN_CHEST.get(),
                com.leclowndu93150.loottickets.client.FriendermanChestRenderer::new
            );
        }

        @SubscribeEvent
        public static void addPlayerLayers(EntityRenderersEvent.AddLayers event) {
            for (var skin : event.getSkins()) {
                var renderer = event.getSkin(skin);
                if (renderer instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer playerRenderer) {
                    playerRenderer.addLayer(new net.minecraft.client.renderer.entity.layers.RenderLayer<net.minecraft.client.player.AbstractClientPlayer, net.minecraft.client.model.PlayerModel<net.minecraft.client.player.AbstractClientPlayer>>(playerRenderer) {
                        @Override
                        public void render(
                            com.mojang.blaze3d.vertex.PoseStack poseStack,
                            net.minecraft.client.renderer.MultiBufferSource bufferSource,
                            int packedLight,
                            net.minecraft.client.player.AbstractClientPlayer player,
                            float limbSwing,
                            float limbSwingAmount,
                            float partialTick,
                            float ageInTicks,
                            float netHeadYaw,
                            float headPitch
                        ) {
                            if (player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(ModItems.CHILLED_SUNGLASSES.get())) {
                                com.leclowndu93150.loottickets.client.SunglassesWornRenderer.renderOnHead(
                                    this.getParentModel(), poseStack, bufferSource
                                );
                            }
                            if (player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(ModItems.CAT_SHAME_BILLBOARD.get())) {
                                com.leclowndu93150.loottickets.client.CatBillboardRenderer.renderOnTorso(
                                    this.getParentModel(), poseStack, bufferSource, packedLight
                                );
                            }
                        }
                    });
                }
            }
        }

        @SubscribeEvent
        public static void onModifyBakingResult(net.neoforged.neoforge.client.event.ModelEvent.ModifyBakingResult event) {
            net.minecraft.client.renderer.texture.TextureAtlasSprite sprite = event.getTextureGetter().apply(
                new net.minecraft.client.resources.model.Material(
                    net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS,
                    com.leclowndu93150.loottickets.client.GlowSymbolBakedModel.ATLAS_SPRITE_ID
                )
            );
            var models = event.getModels();
            for (var state : ModBlocks.GLOW_SYMBOL_MARK.get().getStateDefinition().getPossibleStates()) {
                var mrl = net.minecraft.client.renderer.block.BlockModelShaper.stateToModelLocation(state);
                var existing = models.get(mrl);
                if (existing != null) {
                    models.put(mrl, new com.leclowndu93150.loottickets.client.GlowSymbolBakedModel(existing, sprite));
                }
            }
        }

        @SubscribeEvent
        public static void registerBlockColors(RegisterColorHandlersEvent.Block event) {
            event.register((state, level, pos, tintIndex) -> {
                if (level != null && pos != null
                    && level.getBlockEntity(pos) instanceof com.leclowndu93150.loottickets.block.GlowSymbolMarkBlockEntity be) {
                    if (tintIndex == 0) {
                        return 0xFF000000 | be.getGlowRgb();
                    }
                    if (tintIndex == 1) {
                        return 0xFF000000 | be.getOutlineRgb();
                    }
                }
                return tintIndex == 1 ? 0xFF473F13 : 0xFFFFE246;
            }, ModBlocks.GLOW_SYMBOL_MARK.get());
        }

        @SubscribeEvent
        public static void registerClientExtensions(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
            event.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                private com.leclowndu93150.loottickets.client.GlowMarkerItemRenderer renderer;

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (this.renderer == null) {
                        this.renderer = new com.leclowndu93150.loottickets.client.GlowMarkerItemRenderer();
                    }
                    return this.renderer;
                }
            }, ModItems.GLOW_MARKER.get());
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
                    LootTicketData data = stack.get(ModDataComponents.LOOT_TICKET_DATA.get());
                    if (data != null) {
                        return tintIndex == 1
                            ? com.leclowndu93150.loottickets.item.MobTicketItem.getPrimaryColor(data.lootTable())
                            : com.leclowndu93150.loottickets.item.MobTicketItem.getSecondaryColor(data.lootTable());
                    }
                    return tintIndex == 1 ? 0xFFE05263 : 0xFFFFD166;
                }
                return -1;
            }, ModItems.MOB_TICKET.get());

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
