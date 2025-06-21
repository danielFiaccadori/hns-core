package net.dndats.hackersandslashers.common.setup;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.SoulWeaponData;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ModDataComponents {

    public static final DeferredRegister.DataComponents REGISTRAR =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, HackersAndSlashers.MODID);

    public static final Supplier<DataComponentType<SoulWeaponData>> SOUL_WEAPON_DATA =
            REGISTRAR.registerComponentType(
                    "soul_weapon_data",
                    builder -> builder
                            .persistent(SoulWeaponData.CODEC)
                            .networkSynchronized(SoulWeaponData.STREAM_CODEC)
            );

    public static void register(IEventBus eventBus) {
        REGISTRAR.register(eventBus);
    }

}
