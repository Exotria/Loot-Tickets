package com.leclowndu93150.loottickets.catalog;

import com.leclowndu93150.loottickets.Config;
import com.leclowndu93150.loottickets.component.LootTicketData;
import com.leclowndu93150.loottickets.component.SpawnerTicketData;
import com.leclowndu93150.loottickets.item.LootTicketItem;
import com.leclowndu93150.loottickets.item.SpawnerTicketItem;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import com.leclowndu93150.loottickets.registry.ModItems;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootTable;

import javax.annotation.Nullable;

/**
 * Canonical typed identifier for any catalogable / printable ticket (Chest Loot Ticket,
 * Mob Loot Ticket, or Spawner Ticket).
 */
public record CatalogKey(Kind kind, ResourceLocation id) implements Comparable<CatalogKey> {

    public enum Kind {
        CHEST("chest"),
        MOB("mob"),
        SPAWNER("spawner");

        public final String prefix;

        Kind(String prefix) {
            this.prefix = prefix;
        }

        public int getBlueprintThreshold() {
            return switch (this) {
                case CHEST -> Math.max(1, Config.catalogChestBlueprintCost);
                case MOB -> Math.max(1, Config.catalogMobBlueprintCost);
                case SPAWNER -> Math.max(1, Config.catalogSpawnerBlueprintCost);
            };
        }

        @Nullable
        public static Kind fromPrefix(String prefix) {
            for (Kind k : values()) {
                if (k.prefix.equals(prefix)) {
                    return k;
                }
            }
            return null;
        }
    }

    public static final Codec<CatalogKey> CODEC = Codec.STRING.comapFlatMap(
        raw -> {
            CatalogKey parsed = parse(raw);
            return parsed != null
                ? DataResult.success(parsed)
                : DataResult.error(() -> "Invalid CatalogKey: " + raw);
        },
        CatalogKey::encode
    );

    public static final StreamCodec<ByteBuf, CatalogKey> STREAM_CODEC = ByteBufCodecs.STRING_UTF8.map(
        raw -> {
            CatalogKey parsed = parse(raw);
            if (parsed == null) {
                throw new IllegalArgumentException("Invalid CatalogKey: " + raw);
            }
            return parsed;
        },
        CatalogKey::encode
    );

    public String encode() {
        return kind.prefix + "|" + id.toString();
    }

    @Nullable
    public static CatalogKey parse(String raw) {
        if (raw == null) {
            return null;
        }
        int sep = raw.indexOf('|');
        if (sep <= 0 || sep >= raw.length() - 1) {
            return null;
        }
        Kind kind = Kind.fromPrefix(raw.substring(0, sep));
        if (kind == null) {
            return null;
        }
        ResourceLocation loc = ResourceLocation.tryParse(raw.substring(sep + 1));
        if (loc == null) {
            return null;
        }
        return new CatalogKey(kind, loc);
    }

    public static CatalogKey chest(ResourceLocation tableId) {
        return new CatalogKey(Kind.CHEST, tableId);
    }

    public static CatalogKey mob(ResourceLocation tableId) {
        return new CatalogKey(Kind.MOB, tableId);
    }

    public static CatalogKey spawner(ResourceLocation entityId) {
        return new CatalogKey(Kind.SPAWNER, entityId);
    }

    public static CatalogKey fromLootTable(ResourceLocation tableId) {
        String path = tableId.getPath();
        if (path.startsWith("entities/") || path.contains("/entities/")) {
            return mob(tableId);
        }
        return chest(tableId);
    }

    @Nullable
    public static CatalogKey fromStack(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        if (stack.is(ModItems.SPAWNER_TICKET.get())) {
            SpawnerTicketData data = stack.get(ModDataComponents.SPAWNER_TICKET_DATA.get());
            if (data != null && data.entityType() != null) {
                return spawner(data.entityType());
            }
            return null;
        }
        if (stack.is(ModItems.LOOT_TICKET.get())) {
            LootTicketData data = stack.get(ModDataComponents.LOOT_TICKET_DATA.get());
            if (data != null && data.lootTable() != null) {
                return fromLootTable(data.lootTable().location());
            }
            return null;
        }
        return null;
    }

    public ItemStack createTicketStack(int count) {
        int clamped = Math.max(1, Math.min(64, count));
        if (kind == Kind.SPAWNER) {
            return SpawnerTicketItem.createTicket(ModItems.SPAWNER_TICKET.get(), id, clamped);
        }
        ItemStack stack = LootTicketItem.createTicket(
            ModItems.LOOT_TICKET.get(),
            ResourceKey.create(Registries.LOOT_TABLE, id)
        );
        stack.setCount(clamped);
        return stack;
    }

    public String getDisplayName() {
        if (kind == Kind.SPAWNER) {
            return SpawnerTicketItem.getEntityDisplayName(id).getString() + " Spawner";
        }
        return LootTicketItem.formatLootTablePath(id);
    }

    public boolean isDuplicatable() {
        if (kind == Kind.SPAWNER) {
            return Config.isSpawnerDuplicatable(id);
        }
        return Config.isLootTableDuplicatable(id);
    }

    public int getBlueprintThreshold() {
        return kind.getBlueprintThreshold();
    }

    @Override
    public int compareTo(CatalogKey other) {
        int c = Integer.compare(this.kind.ordinal(), other.kind.ordinal());
        if (c != 0) return c;
        return this.getDisplayName().compareToIgnoreCase(other.getDisplayName());
    }
}
