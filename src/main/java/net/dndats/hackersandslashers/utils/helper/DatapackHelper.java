package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.MobData;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.datapacks.MobBehaviorOverride;
import net.dndats.hackersandslashers.datapacks.MobBehaviorOverrideLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.Objects;
import java.util.function.Function;

public class DatapackHelper {

    private static <T> T getOrDefault(MobBehaviorOverride override, Function<MobBehaviorOverride, T> valueGetter, T defaultValue) {
        if (override == null) {
            return defaultValue;
        }
        T value = valueGetter.apply(override);
        return value != null ? value : defaultValue;
    }

    public static double getMobAuditiveAccuracy(Mob mob) {
        ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        MobBehaviorOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);

        Double auditiveAccuracyFromDatapack = getOrDefault(override,
                o -> (o.perception != null) ? o.perception.auditiveAccuracy : null,
                null
        );

        return Objects.requireNonNullElse(auditiveAccuracyFromDatapack, 0.5);
    }

    public static int getMobLightSensibility(Mob mob) {
        ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        MobBehaviorOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);

        Integer lightSensibilityFromDatapack = getOrDefault(override,
                o -> (o.perception != null) ? o.perception.lightSensibility : null,
                null
        );

        return Objects.requireNonNullElse(lightSensibilityFromDatapack, 1);
    }

    public static double getMobVisualAccuracy(Mob mob) {
        ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        MobBehaviorOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);

        Double visualAccuracyFromDatapack = getOrDefault(override,
                o -> (o.perception != null) ? o.perception.visualAccuracy : null,
                null
        );

        return Objects.requireNonNullElse(visualAccuracyFromDatapack, 0.5);
    }

    public static int getMobVisionRange(Mob mob) {
        ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        MobBehaviorOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);
        MobData data = mob.getData(ModDataAttachments.MOB_DATA);

        int defaultVisionRange = (int) mob.getAttributeValue(Attributes.FOLLOW_RANGE);

        Integer visionRangeFromDatapack = getOrDefault(override,
                o -> (o.perception != null) ? o.perception.visionRange : null,
                null
        );

        return Math.max(0, Objects.requireNonNullElseGet(visionRangeFromDatapack,
                () -> defaultVisionRange - data.getVisionRangePenalty()));
    }

    public static int getMobListeningRange(Mob mob) {
        ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        MobBehaviorOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);
        MobData data = mob.getData(ModDataAttachments.MOB_DATA);

        int defaultListeningRange = (int) mob.getAttributeValue(Attributes.FOLLOW_RANGE);

        Integer listeningRangeFromDatapack = getOrDefault(override,
                o -> (o.perception != null) ? o.perception.listeningRange : null,
                null
        );

        return Math.max(0, Objects.requireNonNullElseGet(listeningRangeFromDatapack,
                () -> defaultListeningRange - data.getListeningRangePenalty()));
    }

    public static double getMobFov(LivingEntity entity) {
        ResourceLocation entityId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        MobBehaviorOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(entityId);
        boolean hasMultipleTargets = entity instanceof Mob mob ? TargetSelectorHelper.getTargets(mob).size() > 1 : false;

        Integer fovFromDatapack = getOrDefault(override,
                o -> (o.perception != null) ? o.perception.fieldOfView : null,
                null
        );

        if (hasMultipleTargets) {
            return 360;
        } else {
            if (fovFromDatapack != null) {
                return Math.max(0, fovFromDatapack.doubleValue());
            } else {
                return Math.max(0, HackersAndSlashers.serverConfig.mob_fov);
            }
        }
    }

}
