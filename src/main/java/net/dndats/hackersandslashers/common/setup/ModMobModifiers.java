package net.dndats.hackersandslashers.common.setup;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.datapacks.IMobModifier;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.MobModifierInfo;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class ModMobModifiers {

    private static final Map<ResourceLocation, MobModifierInfo> REGISTRY = new HashMap<>();

     public static void registerAll() {
        register("farsighted", config -> {
            config.visionRange = config.visionRange * 2;
        }, "▽");
         register("boss", config -> {
             config.visionRange = 64;
             config.listeningRange = 64;
             config.fieldOfView = 360;
             config.hasTrueVision = true;
         }, "⭐");
        register("marksman", config -> {
            config.visualAccuracy = 2.0;
            config.rangedAttackRange = Float.valueOf(config.visionRange);
        }, "\uD83C\uDFF9");
        register("nearsighted", config -> {
            config.visionRange = (int)(config.visionRange * 0.5);
        }, "△");
        register("blind", config -> {
            config.visionRange = 0;
            config.hasTrueVision = false;
        }, "⌀");
        register("deaf", config -> {
            config.listeningRange = 0;
        }, "♮");
        register("attentive", config -> {
            config.auditiveAccuracy = 2.0;
        }, "♪");
        register("omniscient", config -> {
            config.fieldOfView = 360;
        }, "☀");
        register("collective_mind", config -> {
            config.collectivePerception = true;
        }, "⁂");
        register("nocturnal", config -> {
            config.lightSensibility = 15f;
        }, "☽");
        register("true_vision", config -> {
            config.hasTrueVision = true;
        }, "◎");
        register("lazy", config -> {
            config.canSearch = false;
            config.canLookAround = false;
        }, "⌛");
        register("relentless", config -> {
            config.canChangeTarget = false;
        }, "\uD83E\uDE93");
         register("berserker", config -> {
             config.canChangeTarget = false;
             config.hasTrueVision = true;
         }, "✘");
        register("animal", config -> {
            config.fieldOfView = 280;
        }, "♥");
    }

    private static void register(String id, IMobModifier modifier, String asciiIcon) {
        REGISTRY.put(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, id), new MobModifierInfo(modifier, asciiIcon));
    }

    public static Optional<String> getIcon(ResourceLocation id) {
         return Optional.ofNullable(REGISTRY.get(id))
                 .map(MobModifierInfo::asciiIcon);
    }

    public static Optional<IMobModifier> getModifier(ResourceLocation id) {
        return Optional.ofNullable(REGISTRY.get(id))
                .map(MobModifierInfo::modifier);
    }

}
