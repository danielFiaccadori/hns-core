package net.dndats.hackersandslashers.registry;

import net.dndats.hackersandslashers.assets.AbstractCriticalHit;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NewRegistryEvent;
import net.neoforged.neoforge.registries.RegistryBuilder;

public class CriticalRegistries {

    public static final ResourceKey<Registry<AbstractCriticalHit>> CRITICAL_REGISTRY =
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "critical_hits"));
    public static final DeferredRegister<AbstractCriticalHit> CRITICAL_TYPES = DeferredRegister.create(CRITICAL_REGISTRY, HackersAndSlashers.MODID);

    public static final Registry<AbstractCriticalHit> REGISTRY = new RegistryBuilder<>(CRITICAL_REGISTRY).create();

    public static void registerRegistry(final NewRegistryEvent event) {
        HackersAndSlashers.LOGGER.info("Registering Critical Hit Registry");
        event.register(REGISTRY);
    }

    public static Registry<AbstractCriticalHit> getRegistry(RegistryAccess accessor) {
        return accessor.registryOrThrow(CRITICAL_REGISTRY);
    }

    public static void register(IEventBus eventBus) {
        CRITICAL_TYPES.register(eventBus);
    }

}
