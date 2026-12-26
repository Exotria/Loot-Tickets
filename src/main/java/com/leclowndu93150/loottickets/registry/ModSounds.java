package com.leclowndu93150.loottickets.registry;

import com.leclowndu93150.loottickets.LootTickets;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModSounds {

    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
        DeferredRegister.create(Registries.SOUND_EVENT, LootTickets.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> FRIENDERMAN_GREET =
        register("entity.frienderman.greet");

    public static final DeferredHolder<SoundEvent, SoundEvent> FRIENDERMAN_PICKUP =
        register("entity.frienderman.pickup");

    public static final DeferredHolder<SoundEvent, SoundEvent> FRIENDERMAN_DELIVER =
        register("entity.frienderman.deliver");

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, name);
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(id));
    }
}
