package net.dndats.hackersandslashers.datapacks;

import com.google.gson.JsonObject;

public class MobBehaviorOverride {

    public PerceptionConfig perception = null;

    public static class PerceptionConfig {
        public Boolean hasTrueVision = null;

        public Double visualAccuracy = null;
        public Double auditiveAccuracy = null;

        public Integer lightSensibility = null;
        public Integer fieldOfView = null;
        public Integer listeningRange = null;
        public Integer visionRange = null;

        public Integer patrollingAwareness = null;
        public Integer searchingAwareness = null;
        public Integer panickingAwareness = null;

        public static PerceptionConfig fromJson(JsonObject json) {
            PerceptionConfig config = new PerceptionConfig();

            if (json.has("hasTrueVision")) {
                config.hasTrueVision = json.get("hasTrueVision").getAsBoolean();
            }
            if (json.has("visualAccuracy")) {
                config.visualAccuracy = json.get("visualAccuracy").getAsDouble();
            }
            if (json.has("auditiveAccuracy")) {
                config.auditiveAccuracy = json.get("auditiveAccuracy").getAsDouble();
            }
            if (json.has("lightSensibility")) {
                config.lightSensibility = json.get("lightSensibility").getAsInt();
            }
            if (json.has("fieldOfView")) {
                config.fieldOfView = json.get("fieldOfView").getAsInt();
            }
            if (json.has("listeningRange")) {
                config.fieldOfView = json.get("listeningRange").getAsInt();
            }
            return config;
        }
    }

    public static MobBehaviorOverride fromJson(JsonObject json) {
        MobBehaviorOverride override = new MobBehaviorOverride();

        if (json.has("perception")) {
            JsonObject perceptionJson = json.get("perception").getAsJsonObject();
            override.perception = PerceptionConfig.fromJson(perceptionJson);
        }

        // TODO: add other future sections

        return override;
    }
}
