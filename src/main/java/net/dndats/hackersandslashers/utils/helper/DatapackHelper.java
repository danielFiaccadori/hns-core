package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.MobData;
import net.dndats.hackersandslashers.common.setup.ModData;
import net.dndats.hackersandslashers.datapacks.MobBehaviorOverride;
import net.dndats.hackersandslashers.datapacks.MobBehaviorOverrideLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.Objects;
import java.util.function.Function;

public class DatapackHelper {

    public static <T> T getOrDefault(MobBehaviorOverride override, Function<MobBehaviorOverride, T> valueGetter, T defaultValue) {
        if (override == null) {
            return defaultValue;
        }
        T value = valueGetter.apply(override);
        return value != null ? value : defaultValue;
    }

    public static int getMobVisionRange(Mob mob) {
        ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        MobBehaviorOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);
        MobData data = mob.getData(ModData.MOB_DATA);

        Integer visionRangeFromDatapack = getOrDefault(override,
                o -> (o.perception != null) ? o.perception.visionRange : null,
                null
        );

        return Objects.requireNonNullElseGet(visionRangeFromDatapack,
                () -> (int) mob.getAttributeValue(Attributes.FOLLOW_RANGE) - data.getVisionRangePenalty());
    }

    public static int getMobListeningRange(Mob mob) {
        ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        MobBehaviorOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);
        MobData data = mob.getData(ModData.MOB_DATA);

        Integer listeningRangeFromDatapack = getOrDefault(override,
                o -> (o.perception != null) ? o.perception.listeningRange : null,
                null
        );

        return Objects.requireNonNullElseGet(listeningRangeFromDatapack,
                () -> (int) mob.getAttributeValue(Attributes.FOLLOW_RANGE) - data.getListeningRangePenalty());
    }

    public static double getMobFov(Mob mob) {
        ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        MobBehaviorOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);

        Integer fovFromDatapack = getOrDefault(override,
                o -> (o.perception != null) ? o.perception.fieldOfView : null,
                null
        );

        if (fovFromDatapack != null) {
            return fovFromDatapack.doubleValue();
        } else {
            return HackersAndSlashers.serverConfig.mob_fov;
        }
    }

}
