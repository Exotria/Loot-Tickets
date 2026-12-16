package com.leclowndu93150.loottickets.item;

import com.leclowndu93150.loottickets.component.SpawnerTicketData;
import com.leclowndu93150.loottickets.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.TooltipFlag;

import java.awt.*;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class SpawnerTicketItem extends Item {

    public SpawnerTicketItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        SpawnerTicketData data = stack.get(ModDataComponents.SPAWNER_TICKET_DATA.get());
        if (data != null) {
            tooltipComponents.add(getEntityDisplayName(data.entityType()).copy()
                .append(Component.literal(" "))
                .append(Component.translatable("item.loottickets.spawner_ticket.spawner_suffix"))
                .withStyle(ChatFormatting.LIGHT_PURPLE));
            tooltipComponents.add(Component.translatable("item.loottickets.spawner_ticket.tooltip")
                .withStyle(ChatFormatting.GRAY));

            if (tooltipFlag.isAdvanced()) {
                tooltipComponents.add(Component.literal(data.entityType().toString())
                    .withStyle(ChatFormatting.DARK_GRAY));
            }
        }
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }

    public static Component getEntityDisplayName(ResourceLocation entityId) {
        Optional<EntityType<?>> entityType = BuiltInRegistries.ENTITY_TYPE.getOptional(entityId);
        if (entityType.isPresent()) {
            return entityType.get().getDescription();
        }
        return Component.literal(formatEntityPath(entityId));
    }

    public static String formatEntityPath(ResourceLocation entityId) {
        return Arrays.stream(entityId.getPath().split("[_/]"))
            .filter(s -> !s.isEmpty())
            .map(s -> Character.toUpperCase(s.charAt(0)) + s.substring(1).toLowerCase())
            .collect(Collectors.joining(" "));
    }

    public static int getPrimaryColor(ResourceLocation entityId) {
        if (entityId == null) {
            return 0xFF5CE1E6;
        }
        Optional<EntityType<?>> entityType = BuiltInRegistries.ENTITY_TYPE.getOptional(entityId);
        if (entityType.isPresent()) {
            SpawnEggItem egg = SpawnEggItem.byId(entityType.get());
            if (egg != null) {
                return 0xFF000000 | egg.getColor(0);
            }
        }
        int hash = entityId.toString().hashCode();
        float hue = (hash & 0xFFFF) / 65535.0f;
        return 0xFF000000 | Color.HSBtoRGB(hue, 0.65f, 0.85f);
    }

    public static int getSecondaryColor(ResourceLocation entityId) {
        if (entityId == null) {
            return 0xFFFFB74D;
        }
        Optional<EntityType<?>> entityType = BuiltInRegistries.ENTITY_TYPE.getOptional(entityId);
        if (entityType.isPresent()) {
            SpawnEggItem egg = SpawnEggItem.byId(entityType.get());
            if (egg != null) {
                return 0xFF000000 | egg.getColor(1);
            }
        }
        int hash = entityId.toString().hashCode() * 31 + 17;
        float hue = (hash & 0xFFFF) / 65535.0f;
        return 0xFF000000 | Color.HSBtoRGB(hue, 0.75f, 0.95f);
    }

    public static ItemStack createTicket(Item ticketItem, ResourceLocation entityId) {
        return createTicket(ticketItem, entityId, 1);
    }

    public static ItemStack createTicket(Item ticketItem, ResourceLocation entityId, int count) {
        ItemStack stack = new ItemStack(ticketItem, count);
        stack.set(ModDataComponents.SPAWNER_TICKET_DATA.get(), new SpawnerTicketData(entityId));
        return stack;
    }
}
