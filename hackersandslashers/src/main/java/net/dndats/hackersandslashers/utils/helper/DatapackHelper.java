package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.setup.ModMobModifiers;
import net.dndats.hackersandslashers.scripting.loaders.MobBehaviorOverrideLoader;
import net.dndats.hackersandslashers.scripting.script_classes.MobModifiersOverride;
import net.dndats.hackersandslashers.mixin.accessor.RangedBowAttackGoalAccessor;
import net.dndats.hackersandslashers.mixin.accessor.RangedCrossbowAttackAccessor;
import net.dndats.hackersandslashers.mixin.modifier.RangedAttackGoalAccessor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedCrossbowAttackGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.warden.Warden;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Collections;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class DatapackHelper {

    public static MobModifiersOverride.PerceptionConfig getResolvedPerceptionConfig(Mob mob) {
        ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        MobModifiersOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);

        MobModifiersOverride.PerceptionConfig resolvedConfig = new MobModifiersOverride.PerceptionConfig();

        int followRange = (int) mob.getAttributeValue(Attributes.FOLLOW_RANGE);

        resolvedConfig.visionRange = Math.max(16, followRange / 2);
        resolvedConfig.listeningRange = Math.max(16, followRange / 4);

        resolvedConfig.fieldOfView = 160;
        resolvedConfig.lightSensibility = 0f;
        resolvedConfig.visualAccuracy = 1.0;
        resolvedConfig.auditiveAccuracy = 1.0;
        resolvedConfig.packTactics = false;
        resolvedConfig.canSearch = true;
        resolvedConfig.canLookAround = true;
        resolvedConfig.canSwitchTargets = true;
        resolvedConfig.hasTrueSight = false;

        if (override != null) {
            if (override.perception != null) {
                MobModifiersOverride.PerceptionConfig jsonConfig = override.perception;
                if (jsonConfig.visionRange != null) resolvedConfig.visionRange = jsonConfig.visionRange;
                if (jsonConfig.listeningRange != null) resolvedConfig.listeningRange = jsonConfig.listeningRange;
                if (jsonConfig.fieldOfView != null) resolvedConfig.fieldOfView = jsonConfig.fieldOfView;
                if (jsonConfig.lightSensibility != null) resolvedConfig.lightSensibility = jsonConfig.lightSensibility;
                if (jsonConfig.visualAccuracy != null) resolvedConfig.visualAccuracy = jsonConfig.visualAccuracy;
                if (jsonConfig.auditiveAccuracy != null) resolvedConfig.auditiveAccuracy = jsonConfig.auditiveAccuracy;
                if (jsonConfig.hasTrueSight != null) resolvedConfig.hasTrueSight = jsonConfig.hasTrueSight;
                if (jsonConfig.packTactics != null) resolvedConfig.packTactics = jsonConfig.packTactics;
                if (jsonConfig.canSearch != null) resolvedConfig.canSearch = jsonConfig.canSearch;
                if (jsonConfig.canLookAround != null) resolvedConfig.canLookAround = jsonConfig.canLookAround;
                if (jsonConfig.hasTrueSight != null) resolvedConfig.hasTrueSight = jsonConfig.hasTrueSight;
                if (jsonConfig.canSwitchTargets != null) resolvedConfig.canSwitchTargets = jsonConfig.canSwitchTargets;
                if (jsonConfig.rangedAttackRange != null) resolvedConfig.rangedAttackRange = jsonConfig.rangedAttackRange;
            }
            if (!override.modifiers.isEmpty()) {
                for (String modifierId : override.modifiers) {
                    ModMobModifiers.getModifier(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, modifierId)).ifPresent(trait -> trait.apply(resolvedConfig));
                }
            }
        } else {
            List<String> defaultModifiers = autogenerateModifiers(mob);
            for (String modifierIdStr : defaultModifiers) {
                ResourceLocation modifierId = ResourceLocation.tryParse(modifierIdStr);
                if (modifierId != null) {
                    ModMobModifiers.getModifier(modifierId).ifPresent(trait -> trait.apply(resolvedConfig));
                }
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
        return getResolvedPerceptionConfig(mob).canSwitchTargets;
    }

    public static boolean hasMobTrueVision(Mob mob) {
        return getResolvedPerceptionConfig(mob).hasTrueSight;
    }

    public static boolean canMobLookAround(Mob mob) {
        return getResolvedPerceptionConfig(mob).canLookAround;
    }

    public static boolean canMobSearchTarget(Mob mob) {
        return getResolvedPerceptionConfig(mob).canSearch;
    }

    public static boolean hasMobCollectivePerception(Mob mob) {
        return getResolvedPerceptionConfig(mob).packTactics;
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
        return 160;
    }

    public static List<String> getModifiers(Mob mob) {
        ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        MobModifiersOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);

        if (override != null) {
            return override.modifiers;
        } else {
            return autogenerateModifiers(mob);
        }
    }

    public static boolean hasModifier(Mob mob, String modifierId) {
        ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        MobModifiersOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);

        if (override != null && !override.modifiers.isEmpty()) {
            return override.modifiers.contains(modifierId);
        }

        return false;
    }

    private static List<String> generateBaseType(Mob mob) {
        List<String> modifiers = new ArrayList<>();
        String namespace = HackersAndSlashers.MODID;

        if (mob instanceof Animal) {
            modifiers.add(namespace + ":animal");
        }

        if (EntityHelper.isHumanoid(mob)) {
            modifiers.add(namespace + ":sentient");
        }

        if (EntityHelper.isMonster(mob)) {
            modifiers.add(namespace + ":monster");
        }

        return modifiers;
    }

    private static List<String> generateArchetypes(Mob mob) {
        List<String> modifiers = new ArrayList<>();
        String namespace = HackersAndSlashers.MODID;

        if (EntityHelper.isUndead(mob)) {
            modifiers.add(namespace + ":undead");
        }

        if (mob instanceof AbstractSkeleton) {
            modifiers.add(namespace + ":marksman");
        }

        if (mob instanceof EnderDragon || mob instanceof WitherBoss) {
            modifiers.add(namespace + ":boss");
        }

        if (mob instanceof Warden) {
            modifiers.add(namespace + ":berserker");
        }

        if (mob instanceof AbstractIllager) {
            modifiers.add(namespace + ":relentless");
        }

        if (mob instanceof Spider || mob instanceof Wolf) {
            modifiers.add(namespace + ":pack_tactics");
        }

        return modifiers;
    }

    private static List<String> generateTraits(Mob mob) {
        List<String> modifiers = new ArrayList<>();
        String namespace = HackersAndSlashers.MODID;

        if (EntityHelper.isNocturnalMob(mob)) {
            modifiers.add(namespace + ":nocturnal");
        }

        return modifiers;
    }

    public static List<String> autogenerateModifiers(Mob mob) {
        List<String> modifiers = new ArrayList<>();
        String namespace = HackersAndSlashers.MODID;

        modifiers.addAll(generateBaseType(mob));
        modifiers.addAll(generateArchetypes(mob));
        modifiers.addAll(generateTraits(mob));
//        if (EntityHelper.isNocturnalMob(mob) || mob instanceof Spider || mob instanceof Cat) {
//            modifiers.add(namespace + ":nocturnal");
//        }
//
//        if (mob instanceof AbstractSkeleton) {
//            modifiers.add(namespace + ":vigilant");
//            modifiers.add(namespace + ":farsighted");
//        }
//
//        if (mob instanceof EnderDragon || mob instanceof WitherBoss) {
//            modifiers.add(namespace + ":boss");
//        }
//
//        if (mob instanceof EnderMan) {
//            modifiers.add(namespace + ":true_sight");
//            modifiers.add(namespace + ":farsighted");
//        }
//
//        if (mob instanceof Warden || mob instanceof Bat) {
//            modifiers.add(namespace + ":blind");
//            modifiers.add(namespace + ":attentive");
//        }
//
//        if (mob instanceof Warden) {
//            modifiers.add(namespace + ":berserker");
//        }
//
//        if (mob instanceof AgeableMob) {
//            modifiers.add(namespace + ":dim_sighted");
//        }
//
//        if (mob instanceof Wolf || mob instanceof Spider) {
//            modifiers.add(namespace + ":collective_mind");
//        }
//
//        if (mob instanceof AbstractIllager) {
//            modifiers.add(namespace + ":relentless");
//        }
//
//        if (mob instanceof FlyingMob || mob instanceof EnderDragon) {
//            modifiers.add(namespace + ":farsighted");
//        }
//
//        if (mob instanceof Animal) {
//            modifiers.add(namespace + ":animal");
//        }

        return modifiers;
    }

    public static List<WeaponComboStep> getMobMoveset(Mob mob) {
        ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        MobModifiersOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);
        if (override == null || override.combat == null) return Collections.emptyList();

        ItemStack mainHand = mob.getMainHandItem();
        ItemStack offHand = mob.getOffhandItem();
        MobModifiersOverride.CombatConfig combat = override.combat;

        if (!mainHand.isEmpty()) {
            String itemId = BuiltInRegistries.ITEM.getKey(mainHand.getItem()).toString();
            if (combat.overrides.containsKey(itemId) && !combat.overrides.get(itemId).isEmpty()) {
                return combat.overrides.get(itemId);
            }

            for (TagKey<Item> tag : mainHand.getTags().toList()) {
                String tagStr = "#" + tag.location().toString();
                if (combat.overrides.containsKey(tagStr) && !combat.overrides.get(tagStr).isEmpty()) {
                    return combat.overrides.get(tagStr);
                }
            }

            WeaponHandedness handedness = ItemHelper.getHandedness(mainHand);
            if (handedness == WeaponHandedness.TWO_HANDED) {
                if (!combat.twoHanded.isEmpty()) return combat.twoHanded;
            } else {
                boolean isOffhandWeaponOrShield = !offHand.isEmpty() && (ItemHelper.isMeleeWeapon(offHand) || ItemHelper.isShield(offHand) || ItemHelper.isRangedWeapon(offHand));
                if (isOffhandWeaponOrShield && !combat.oneHandedDual.isEmpty()) {
                    return combat.oneHandedDual;
                }
                if (!combat.oneHandedSingle.isEmpty()) return combat.oneHandedSingle;
            }
        }
        
        return combat.moveset != null && !combat.moveset.isEmpty() ? combat.moveset : combat.unarmedMoveset;
    }
}
