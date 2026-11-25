package net.dndats.hackersandslashers.common.setup;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.script_classes.IMobModifier;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.modifier.MobModifierInfo;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.modifier.MobModifierType;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class ModMobModifiers {

    private static final Map<ResourceLocation, MobModifierInfo> REGISTRY = new HashMap<>();

    public static void registerAll() {

        // Traits

        register("vigilant", config -> {
            config.visionRange = config.visionRange * 2;
        }, "▽", MobModifierType.TRAIT);
        register("dim_sighted", config -> {
            config.visionRange = (int) (config.visionRange * 0.5);
        }, "△", MobModifierType.TRAIT);
        register("blind", config -> {
            config.visionRange = 0;
        }, "⌀", MobModifierType.TRAIT);
        register("deaf", config -> {
            config.listeningRange = 0;
        }, "♮", MobModifierType.TRAIT);
        register("attentive", config -> {
            config.auditiveAccuracy = 2.0;
        }, "♪", MobModifierType.TRAIT);
        register("all_seeing", config -> {
            config.fieldOfView = 360;
        }, "☀", MobModifierType.TRAIT);
        register("nocturnal", config -> {
            config.lightSensibility = 15f;
        }, "☽", MobModifierType.TRAIT);

        // Nature

        register("animal", config -> {
            config.fieldOfView = 280;
        }, "\uD83D\uDC3E", MobModifierType.NATURE);
        register("sentient", config -> {
            config.fieldOfView = 180;
        }, "\uD83D\uDC64", MobModifierType.NATURE);
        register("monster", config -> {
            config.fieldOfView = 120;
        }, "\uD83C\uDF00", MobModifierType.NATURE);

        // Archetypes

        register("marksman", config -> {
            config.visualAccuracy = 2.0;
            config.rangedAttackRange = Float.valueOf(config.visionRange);
        }, "\uD83C\uDFF9", MobModifierType.ARCHETYPE);
        register("pack_tactics", config -> {
            config.packTactics = true;
        }, "⁂", MobModifierType.ARCHETYPE);
        register("boss", config -> {
            config.visionRange = 64;
            config.listeningRange = 64;
            config.fieldOfView = 360;
            config.hasTrueSight = true;
        }, "⭐", MobModifierType.ARCHETYPE);
        register("berserker", config -> {
            config.canSwitchTargets = false;
            config.hasTrueSight = true;
        }, "✘", MobModifierType.ARCHETYPE);
        register("relentless", config -> {
            config.canSwitchTargets = false;
        }, "⛓", MobModifierType.ARCHETYPE);
        register("lazy", config -> {
            config.canSearch = false;
            config.canLookAround = false;
        }, "⌛", MobModifierType.ARCHETYPE);
        register("true_sight", config -> {
            config.hasTrueSight = true;
        }, "◎", MobModifierType.ARCHETYPE);
        register("undead", config -> {
            config.canLookAround = false;
            // TODO: Improve this later
        }, "\uD83D\uDC7B", MobModifierType.ARCHETYPE);

    }

    private static void register(String id, IMobModifier modifier, String asciiIcon, MobModifierType type) {
        REGISTRY.put(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, id), new MobModifierInfo(modifier, asciiIcon, type));
    }

    public static Optional<String> getIcon(ResourceLocation id) {
        return Optional.ofNullable(REGISTRY.get(id))
                .map(MobModifierInfo::asciiIcon);
    }

    public static Optional<MobModifierType> getType(ResourceLocation id) {
        return Optional.ofNullable(REGISTRY.get(id))
                .map(MobModifierInfo::type);
    }

    public static Optional<IMobModifier> getModifier(ResourceLocation id) {
        return Optional.ofNullable(REGISTRY.get(id))
                .map(MobModifierInfo::modifier);
    }

}
