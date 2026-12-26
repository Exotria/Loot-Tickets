package com.leclowndu93150.loottickets.registry;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.catalog.PlayerCatalogData;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public class ModAttachments {

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
        DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, LootTickets.MODID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PlayerCatalogData>> PLAYER_CATALOG =
        ATTACHMENT_TYPES.register("player_catalog", () ->
            AttachmentType.builder(() -> PlayerCatalogData.EMPTY)
                .serialize(PlayerCatalogData.CODEC)
                .copyOnDeath()
                .build()
        );
}
