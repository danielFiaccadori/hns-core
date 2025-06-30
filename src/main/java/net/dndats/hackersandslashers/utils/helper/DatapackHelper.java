package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.setup.ModMobModifiers;
import net.dndats.hackersandslashers.datapacks.MobModifiersOverride;
import net.dndats.hackersandslashers.datapacks.MobBehaviorOverrideLoader;
import net.dndats.hackersandslashers.mixin.modifier.RangedAttackGoalAccessor;
import net.dndats.hackersandslashers.mixin.modifier.RangedBowAttackGoalAccessor;
import net.dndats.hackersandslashers.mixin.modifier.RangedCrossbowAttackAccessor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedCrossbowAttackGoal;

import java.util.List;
import java.util.Objects;

public class DatapackHelper {

    public static MobModifiersOverride.PerceptionConfig getResolvedPerceptionConfig(Mob mob) {
        ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        MobModifiersOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);

        MobModifiersOverride.PerceptionConfig resolvedConfig = new MobModifiersOverride.PerceptionConfig();

        int followRange = (int) mob.getAttributeValue(Attributes.FOLLOW_RANGE);

        resolvedConfig.visionRange = Math.max(16, followRange / 2);
        resolvedConfig.listeningRange = Math.max(16, followRange / 4);

        resolvedConfig.fieldOfView = HackersAndSlashers.serverConfig.default_mob_fov;
        resolvedConfig.lightSensibility = 0f;
        resolvedConfig.visualAccuracy = 1.0;
        resolvedConfig.auditiveAccuracy = 1.0;
        resolvedConfig.collectivePerception = false;
        resolvedConfig.canSearch = true;
        resolvedConfig.canLookAround = true;
        resolvedConfig.canChangeTarget = true;
        resolvedConfig.hasTrueVision = false;

        if (override == null) {
            return resolvedConfig;
        }

        if (override.perception != null) {
            MobModifiersOverride.PerceptionConfig jsonConfig = override.perception;
            if (jsonConfig.visionRange != null) resolvedConfig.visionRange = jsonConfig.visionRange;
            if (jsonConfig.listeningRange != null) resolvedConfig.listeningRange = jsonConfig.listeningRange;
            if (jsonConfig.fieldOfView != null) resolvedConfig.fieldOfView = jsonConfig.fieldOfView;
            if (jsonConfig.lightSensibility != null) resolvedConfig.lightSensibility = jsonConfig.lightSensibility;
            if (jsonConfig.visualAccuracy != null) resolvedConfig.visualAccuracy = jsonConfig.visualAccuracy;
            if (jsonConfig.auditiveAccuracy != null) resolvedConfig.auditiveAccuracy = jsonConfig.auditiveAccuracy;
            if (jsonConfig.hasTrueVision != null) resolvedConfig.hasTrueVision = jsonConfig.hasTrueVision;
            if (jsonConfig.collectivePerception != null) resolvedConfig.collectivePerception = jsonConfig.collectivePerception;
            if (jsonConfig.canSearch != null) resolvedConfig.canSearch = jsonConfig.canSearch;
            if (jsonConfig.canLookAround != null) resolvedConfig.canLookAround = jsonConfig.canLookAround;
            if (jsonConfig.hasTrueVision != null) resolvedConfig.hasTrueVision = jsonConfig.hasTrueVision;
            if (jsonConfig.canChangeTarget != null) resolvedConfig.canChangeTarget = jsonConfig.canChangeTarget;
            if (jsonConfig.rangedAttackRange != null) resolvedConfig.rangedAttackRange = jsonConfig.rangedAttackRange;
        }

        if (!override.modifiers.isEmpty()) {
            for (String modifierId : override.modifiers) {
                ModMobModifiers.get(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, modifierId)).ifPresent(trait ->
                        trait.apply(resolvedConfig)
                );
            }
        }

        return resolvedConfig;
    }

    public static double getMobRangedAttackRange(Mob mob, Goal goalInstance) {
        MobModifiersOverride.PerceptionConfig resolvedConfig = getResolvedPerceptionConfig(mob);
        Float rangedAttackRange = resolvedConfig.rangedAttackRange;

        if (goalInstance instanceof RangedCrossbowAttackGoal<?>) {
            return Objects.requireNonNullElseGet(rangedAttackRange, () -> ((RangedCrossbowAttackAccessor) goalInstance).getOriginalAttackRadiusSqr());
        } else if (goalInstance instanceof RangedBowAttackGoal<?>) {
            return Objects.requireNonNullElseGet(rangedAttackRange, () -> ((RangedBowAttackGoalAccessor) goalInstance).getOriginalAttackRadiusSqr());
        } else {
            return Objects.requireNonNullElseGet(rangedAttackRange, () -> ((RangedAttackGoalAccessor) goalInstance).getOriginalAttackRadiusSqr());
        }
    }

    public static boolean canChangeTarget(Mob mob) {
        return getResolvedPerceptionConfig(mob).canChangeTarget;
    }

    public static boolean hasMobTrueVision(Mob mob) {
        return getResolvedPerceptionConfig(mob).hasTrueVision;
    }

    public static boolean canMobLookAround(Mob mob) {
        return getResolvedPerceptionConfig(mob).canLookAround;
    }

    public static boolean canMobSearchTarget(Mob mob) {
        return getResolvedPerceptionConfig(mob).canSearch;
    }

    public static boolean hasMobCollectivePerception(Mob mob) {
        return getResolvedPerceptionConfig(mob).collectivePerception;
    }

    public static double getMobAuditiveAccuracy(Mob mob) {
        return getResolvedPerceptionConfig(mob).auditiveAccuracy;
    }

    public static float getMobLightSensibility(Mob mob) {
        return getResolvedPerceptionConfig(mob).lightSensibility;
    }

    public static double getMobVisualAccuracy(Mob mob) {
        return getResolvedPerceptionConfig(mob).visualAccuracy;
    }

    public static double getMobLeashRange(Mob mob) {
        double maxPerceptionRange = getMobMaxPerceptionRange(mob);
        double defaultLeashRange = 64;

        if (maxPerceptionRange > defaultLeashRange) {
            double differenceBetween = maxPerceptionRange - defaultLeashRange;
            return maxPerceptionRange + differenceBetween;
        } else {
            return defaultLeashRange;
        }
    }

    public static double getMobMaxPerceptionRange(Mob mob) {
        return Math.max(getMobVisionRange(mob), getMobListeningRange(mob));
    }

    public static double getMobVisionRange(Mob mob) {
        int resolvedRange = getResolvedPerceptionConfig(mob).visionRange;

        double finalRange = resolvedRange * mob.getData(ModDataAttachments.MOB_DATA).getVisionRangePenalty();
        return Math.max(0, finalRange);
    }

    public static double getMobListeningRange(Mob mob) {
        int resolvedRange = getResolvedPerceptionConfig(mob).listeningRange;

        double finalRange = resolvedRange * mob.getData(ModDataAttachments.MOB_DATA).getListeningRangePenalty();
        return Math.max(0, finalRange);
    }

    public static double getMobFov(LivingEntity entity) {
        if (entity instanceof Mob mob) {
            boolean hasMultipleTargets = TargetSelectorHelper.getTargets(mob).size() > 1;
            if (hasMultipleTargets) return 360;

            return getResolvedPerceptionConfig(mob).fieldOfView;
        }
        return HackersAndSlashers.serverConfig.default_mob_fov;
    }

    public static List<String> getModifiers(Mob mob) {
        ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        MobModifiersOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);

        return override != null ? override.modifiers : List.of();
    }

    public static boolean hasModifier(Mob mob, String modifierId) {
        ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        MobModifiersOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);

        if(override != null && !override.modifiers.isEmpty()) {
            return override.modifiers.contains(modifierId);
        }

        return false;
    }

}
