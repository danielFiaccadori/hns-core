package net.dndats.hackersandslashers.datapacks.models;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents the root data structure of a mob behavior override JSON file.
 * These files are usually located under data/modid/mob_modifiers.
 *
 * <p><b>JSON Example:</b></p>
 * <pre>
 * {
 *   "priority": 10,
 *   "modifiers": ["hackersandslashers:agile", "hackersandslashers:cowardly"],
 *   "perception": {
 *     "visionRange": 32,
 *     "listeningRange": 16,
 *     "fieldOfView": 120,
 *     "visualAccuracy": 0.8,
 *     "auditiveAccuracy": 0.9,
 *     "packTactics": true,
 *     "hasTrueSight": false
 *   }
 * }
 * </pre>
 */
public class MobModifiersOverride {

    public PerceptionConfig perception = new PerceptionConfig();
    public CombatConfig combat = new CombatConfig();

    public Integer priority;

    public List<String> modifiers = new ArrayList<>();

    public static class CombatConfig {
        public Float attackRange = null;
        public Integer parryStartTick = null;
        public Integer parryEndTick = null;
        public List<WeaponComboStep> moveset = new ArrayList<>();

        // Backward compatibility
        public Integer windupTicks = null;

        public static CombatConfig fromJson(JsonObject json) {
            CombatConfig config = new CombatConfig();

            if (json.has("windup_ticks")) {
                config.windupTicks = json.get("windup_ticks").getAsInt();
            }
            if (json.has("attack_range")) {
                config.attackRange = json.get("attack_range").getAsFloat();
            }
            if (json.has("parry_window")) {
                JsonObject parry = json.getAsJsonObject("parry_window");
                if (parry.has("start_tick")) config.parryStartTick = parry.get("start_tick").getAsInt();
                if (parry.has("end_tick")) config.parryEndTick = parry.get("end_tick").getAsInt();
            }
            if (json.has("moveset")) {
                JsonArray movesetArr = json.getAsJsonArray("moveset");
                for (com.google.gson.JsonElement el : movesetArr) {
                    if (el.isJsonObject()) {
                        config.moveset.add(WeaponComboStep.fromJson(el.getAsJsonObject()));
                    }
                }
            }

            return config;
        }
    }

    public static class PerceptionConfig {
        public Boolean hasTrueSight = null;

        public Double visualAccuracy = null;
        public Double auditiveAccuracy = null;

        public Float lightSensibility = null;
        public Integer fieldOfView = null;

        public Integer listeningRange = null;
        public Integer visionRange = null;

        public Boolean packTactics = null;
        public Boolean canSearch = null;
        public Boolean canLookAround = null;
        public Boolean canSwitchTargets = null;

        public Float rangedAttackRange = null;

        public static PerceptionConfig fromJson(JsonObject json) {
            PerceptionConfig config = new PerceptionConfig();

            if (json.has("hasTrueSight")) {
                config.hasTrueSight = json.get("hasTrueSight").getAsBoolean();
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
            if (json.has("packTactics")) {
                config.packTactics = json.get("packTactics").getAsBoolean();
            }
            if (json.has("canSearch")) {
                config.canSearch = json.get("canSearch").getAsBoolean();
            }
            if (json.has("canLookAround")) {
                config.canLookAround = json.get("canLookAround").getAsBoolean();
            }
            if (json.has("canSwitchTargets")) {
                config.canSwitchTargets = json.get("canSwitchTargets").getAsBoolean();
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

        if (json.has("combat")) {
            JsonObject combatJson = json.get("combat").getAsJsonObject();
            override.combat = CombatConfig.fromJson(combatJson);
        }

        return override;
    }
}
