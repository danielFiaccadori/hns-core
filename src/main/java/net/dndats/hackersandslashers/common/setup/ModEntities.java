package net.dndats.hackersandslashers.common.setup;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.manager.stats.rewards.RewardOrbEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ModEntities {

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(BuiltInRegistries.ENTITY_TYPE, HackersAndSlashers.MODID);

    public static Supplier<EntityType<RewardOrbEntity>> REWARD_ORB =
            ENTITY_TYPES.register("reward_orb", () ->
            EntityType.Builder.<RewardOrbEntity>of(RewardOrbEntity::new, MobCategory.MISC)
                    .sized(0.25f, 0.25f)
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .build(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "reward_orb").toString())
    );

    public static void register(IEventBus eventBus) {
        ENTITY_TYPES.register(eventBus);
    }

}


