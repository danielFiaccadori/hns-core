package net.dndats.hackersandslashers.common.setup;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.datapacks.IStealthModifier;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class ModStealthModifiers {

    private static final Map<ResourceLocation, IStealthModifier> REGISTRY = new HashMap<>();

     public static void registerAll() {
        register("FARSIGHTED", config -> {
            config.visionRange = (int)(config.visionRange * 1.5);
        });
        register("MARKSMAN", config -> {
            config.rangedAttackRange = Float.valueOf(config.visionRange);
            config.visualAccuracy = 2.0;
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
    }

    private static void register(String id, IStealthModifier modifier) {
        REGISTRY.put(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, id), modifier);
    }

    public static Optional<IStealthModifier> get(ResourceLocation id) {
        return Optional.ofNullable(REGISTRY.get(id));
    }

}
