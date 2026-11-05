package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;
import com.google.gson.JsonElement;
import java.util.HashMap;
import java.util.Map;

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
public class MobModifiersOverride extends ScriptableObject {

    public PerceptionConfig perception = new PerceptionConfig();
    public CombatConfig combat = new CombatConfig();

    public Integer priority;
    
    public Map<String, String> stances = new HashMap<>();

    public List<String> modifiers = new ArrayList<>();

    public static class CombatConfig {
        public Float attackRange = null;
        public Integer parryStartTick = null;
        public Integer parryEndTick = null;
        
        public List<WeaponComboStep> unarmedMoveset = new ArrayList<>();
        public List<WeaponComboStep> oneHandedSingle = new ArrayList<>();
        public List<WeaponComboStep> oneHandedDual = new ArrayList<>();
        public List<WeaponComboStep> twoHanded = new ArrayList<>();
        public Map<String, List<WeaponComboStep>> overrides = new HashMap<>();

        @Deprecated
        public List<WeaponComboStep> moveset = new ArrayList<>();

        // Backward compatibility
        public Integer windupTicks = null;

        private static List<WeaponComboStep> parseMovesetArray(JsonArray arr) {
            List<WeaponComboStep> list = new ArrayList<>();
            for (JsonElement el : arr) {
                if (el.isJsonObject()) {
                    list.add(WeaponComboStep.fromJson(el.getAsJsonObject()));
                }
            }
            return list;
        }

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
                JsonElement movesetEl = json.get("moveset");
                if (movesetEl.isJsonArray()) {
                    config.unarmedMoveset = parseMovesetArray(movesetEl.getAsJsonArray());
                    config.moveset = config.unarmedMoveset;
                } else if (movesetEl.isJsonObject()) {
                    JsonObject movesetObj = movesetEl.getAsJsonObject();
                    for (String key : movesetObj.keySet()) {
                        JsonElement val = movesetObj.get(key);
                        if (key.equals("unarmed") && val.isJsonArray()) {
                            config.unarmedMoveset = parseMovesetArray(val.getAsJsonArray());
                            config.moveset = config.unarmedMoveset; // fallback default
                        } else if (key.equals("one_handed") && val.isJsonObject()) {
                            JsonObject oh = val.getAsJsonObject();
                            if (oh.has("single") && oh.get("single").isJsonArray()) {
                                config.oneHandedSingle = parseMovesetArray(oh.getAsJsonArray("single"));
                            }
                            if (oh.has("dual") && oh.get("dual").isJsonArray()) {
                                config.oneHandedDual = parseMovesetArray(oh.getAsJsonArray("dual"));
                            }
                        } else if (key.equals("two_handed") && val.isJsonArray()) {
                            config.twoHanded = parseMovesetArray(val.getAsJsonArray());
                        } else if (val.isJsonArray()) {
                            config.overrides.put(key, parseMovesetArray(val.getAsJsonArray()));
                        }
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

        if (json.has("stances")) {
            JsonObject stancesJson = json.get("stances").getAsJsonObject();
            for (String key : stancesJson.keySet()) {
                override.stances.put(key, stancesJson.get(key).getAsString());
            }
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

        override.parseEventsFromJson(json);
        return override;
    }
}
