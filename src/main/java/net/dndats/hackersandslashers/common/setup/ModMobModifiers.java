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
        register("FARSIGHTED", config -> {
            config.visionRange = config.visionRange * 2;
        });
        register("MARKSMAN", config -> {
            config.visualAccuracy = 2.0;
            config.rangedAttackRange = Float.valueOf(config.visionRange);
        });
        register("NEARSIGHTED", config -> {
            config.visionRange = (int)(config.visionRange * 0.5);
        });
        register("BLIND", config -> {
            config.visionRange = 0;
            config.hasTrueVision = false;
        });
        register("DEAF", config -> {
            config.listeningRange = 0;
        });
        register("ATTENTIVE", config -> {
            config.auditiveAccuracy = 2.0;
        });
        register("OMNISCIENT", config -> {
            config.fieldOfView = 360;
        });
        register("COLLECTIVE_MIND", config -> {
            config.collectivePerception = true;
        });
        register("NOCTURNAL", config -> {
            config.lightSensibility = 15f;
        });
        register("TRUE_VISION", config -> {
            config.hasTrueVision = true;
            config.visualAccuracy = 1.0;
            config.fieldOfView = 360;
        });
        register("LAZY", config -> {
            config.canSearch = false;
            config.canLookAround = false;
        });
        register("BERSERKER", config -> {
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
