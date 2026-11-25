package net.dndats.hackersandslashers.registry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

import java.util.HashSet;
import java.util.Set;

public class DynamicSoundRegistry {

    private static final Set<ResourceLocation> registered = new HashSet<>();

    public static void ensureRegistered(ResourceLocation soundId) {
        if (registered.contains(soundId)) return;

        if (BuiltInRegistries.SOUND_EVENT.containsKey(soundId)) {
            registered.add(soundId);
            return;
        }

        SoundEvent soundEvent = SoundEvent.createVariableRangeEvent(soundId);

        Registry.register(BuiltInRegistries.SOUND_EVENT, soundId, soundEvent);

        registered.add(soundId);
    }

}
