package net.dndats.hackersandslashers.common.setup;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.datapacks.IMobModifier;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class ModMobModifiers {

    private static final Map<ResourceLocation, IMobModifier> REGISTRY = new HashMap<>();

     public static void registerAll() {
        register("farsighted", config -> {
            config.visionRange = config.visionRange * 2;
        });
        register("marksman", config -> {
            config.visualAccuracy = 2.0;
            config.rangedAttackRange = Float.valueOf(config.visionRange);
        });
        register("nearsighted", config -> {
            config.visionRange = (int)(config.visionRange * 0.5);
        });
        register("blind", config -> {
            config.visionRange = 0;
            config.hasTrueVision = false;
        });
        register("deaf", config -> {
            config.listeningRange = 0;
        });
        register("attentive", config -> {
            config.auditiveAccuracy = 2.0;
        });
        register("omniscient", config -> {
            config.fieldOfView = 360;
        });
        register("collective_mind", config -> {
            config.collectivePerception = true;
        });
        register("nocturnal", config -> {
            config.lightSensibility = 15f;
        });
        register("true_vision", config -> {
            config.hasTrueVision = true;
            config.visualAccuracy = 1.0;
            config.fieldOfView = 360;
        });
        register("lazy", config -> {
            config.canSearch = false;
            config.canLookAround = false;
        });
        register("berserker", config -> {
            config.canChangeTarget = false;
        });
    }

    private static void register(String id, IMobModifier modifier) {
        REGISTRY.put(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, id), modifier);
    }

    public static Optional<IMobModifier> get(ResourceLocation id) {
        return Optional.ofNullable(REGISTRY.get(id));
    }

}
