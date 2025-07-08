package net.dndats.hackersandslashers.datapacks;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

public class MobModifiersOverride {

    public PerceptionConfig perception = new PerceptionConfig();

    public Integer priority;

    public List<String> modifiers = new ArrayList<>();

    public static class PerceptionConfig {
        public Boolean hasTrueVision = null;

        public Double visualAccuracy = null;
        public Double auditiveAccuracy = null;

        public Float lightSensibility = null;
        public Integer fieldOfView = null;

        public Integer listeningRange = null;
        public Integer visionRange = null;

        public Boolean collectivePerception = null;
        public Boolean canSearch = null;
        public Boolean canLookAround = null;
        public Boolean canChangeTarget = null;

        public Float rangedAttackRange = null;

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
                config.lightSensibility = json.get("lightSensibility").getAsFloat();
            }
            if (json.has("fieldOfView")) {
                config.fieldOfView = json.get("fieldOfView").getAsInt();
            }
            if (json.has("listeningRange")) {
                config.listeningRange = json.get("listeningRange").getAsInt();
            }
            if (json.has("visionRange")) {
                config.visionRange = json.get("visionRange").getAsInt();
            }
            if (json.has("collectivePerception")) {
                config.collectivePerception = json.get("collectivePerception").getAsBoolean();
            }
            if (json.has("canSearch")) {
                config.canSearch = json.get("canSearch").getAsBoolean();
            }
            if (json.has("canLookAround")) {
                config.canLookAround = json.get("canLookAround").getAsBoolean();
            }
            if (json.has("canChangeTarget")) {
                config.canChangeTarget = json.get("canChangeTarget").getAsBoolean();
            }
            if (json.has("rangedAttackRange")) {
                config.rangedAttackRange = json.get("rangedAttackRange").getAsFloat();
            }
            return config;
        }
    }

    public static MobModifiersOverride fromJson(JsonObject json) {
        MobModifiersOverride override = new MobModifiersOverride();

        if (json.has("priority")) {
            override.priority = json.get("priority").getAsInt();
        } else {
            override.priority = 1;
        }

        if (json.has("perception")) {
            JsonObject perceptionJson = json.get("perception").getAsJsonObject();
            override.perception = PerceptionConfig.fromJson(perceptionJson);
        }

        if (json.has("modifiers")) {
            JsonArray modifiers = json.getAsJsonArray("modifiers");
            modifiers.forEach(element -> override.modifiers.add(element.getAsString()));
        }

        // add other future sections

        return override;
    }
}
