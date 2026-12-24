package net.dndats.hackersandslashers.common.setup;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.vfx.DummyVfxEntity;
import net.dndats.hackersandslashers.impl.combat.resources.reward.RewardOrbEntity;
import net.dndats.hackersandslashers.impl.extras.rework.sweeping.SweepingWaveEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModEntities {

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(BuiltInRegistries.ENTITY_TYPE, HackersAndSlashers.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<SweepingWaveEntity>> SWEEPING_WAVE =
            ENTITY_TYPES.register("sweeping_wave", () -> EntityType.Builder.<SweepingWaveEntity>of(SweepingWaveEntity::new, MobCategory.MISC)
                    .sized(1.0F, 0.5F)
                    .clientTrackingRange(4)
                    .updateInterval(2)
                    .setShouldReceiveVelocityUpdates(true)
                    .build("sweeping_wave"));

    public static final DeferredHolder<EntityType<?>, EntityType<RewardOrbEntity>> REWARD_ORB =
            ENTITY_TYPES.register("reward_orb", () -> EntityType.Builder.<RewardOrbEntity>of(RewardOrbEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F)
                    .clientTrackingRange(6)
                    .updateInterval(2)
                    .setShouldReceiveVelocityUpdates(true)
                    .build("reward_orb"));

    public static final DeferredHolder<EntityType<?>, EntityType<DummyVfxEntity>> DUMMY_VFX =
            ENTITY_TYPES.register("dummy_vfx", () -> EntityType.Builder.<DummyVfxEntity>of(DummyVfxEntity::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F)
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .setShouldReceiveVelocityUpdates(false)
                    .build("dummy_vfx"));

    public static void register(IEventBus eventBus) {
        ENTITY_TYPES.register(eventBus);
    }

}

