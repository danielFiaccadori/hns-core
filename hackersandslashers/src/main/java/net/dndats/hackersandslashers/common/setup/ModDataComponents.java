package net.dndats.hackersandslashers.common.setup;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.PairedWeaponData;
import net.dndats.hackersandslashers.common.data.RuneData;
import net.dndats.hackersandslashers.common.data.SoulWeaponData;
import net.dndats.hackersandslashers.common.data.WeaponBondingData;
import net.dndats.hackersandslashers.common.data.WeaponStatsData;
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

    public static final Supplier<DataComponentType<WeaponStatsData>> WEAPON_STATS =
            REGISTRAR.registerComponentType(
                    "weapon_stats",
                    builder -> builder
                            .persistent(WeaponStatsData.CODEC)
                            .networkSynchronized(WeaponStatsData.STREAM_CODEC)
            );

    public static final Supplier<DataComponentType<WeaponBondingData>> WEAPON_BONDING =
            REGISTRAR.registerComponentType(
                    "weapon_bonding",
                    builder -> builder
                            .persistent(WeaponBondingData.CODEC)
                            .networkSynchronized(WeaponBondingData.STREAM_CODEC)
            );

    public static final Supplier<DataComponentType<RuneData>> RUNE_DATA =
            REGISTRAR.registerComponentType(
                    "rune_data",
                    builder -> builder
                            .persistent(RuneData.CODEC)
                            .networkSynchronized(RuneData.STREAM_CODEC)
            );

    public static final Supplier<DataComponentType<RuneData>> ATTACHED_RUNE =
            REGISTRAR.registerComponentType(
                    "attached_rune",
                    builder -> builder
                            .persistent(RuneData.CODEC)
                            .networkSynchronized(RuneData.STREAM_CODEC)
            );

    public static final Supplier<DataComponentType<PairedWeaponData>> PAIRED_WEAPON =
            REGISTRAR.registerComponentType(
                    "paired_weapon",
                    builder -> builder
                            .persistent(PairedWeaponData.CODEC)
                            .networkSynchronized(PairedWeaponData.STREAM_CODEC)
            );

    public static void register(IEventBus eventBus) {
        REGISTRAR.register(eventBus);
    }

}
