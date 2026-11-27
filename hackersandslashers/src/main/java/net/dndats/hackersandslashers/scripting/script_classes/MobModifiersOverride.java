package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Represents the root data structure of a mob behavior override script/JSON file.
 * Located under {@code data/<modid>/scripts/mob_modifiers/} or legacy {@code mob_behavior_override/}.
 */
@HnsObject(
        value = "mob_modifiers",
        aliases = {"mob_modifier", "mob_behavior"},
        directory = "scripts/mob_modifiers",
        alternateDirectories = {"mob_behavior_override"},
        capability = ScriptEventCapability.NONE,
        syncOrder = 40,
        requireSetupBlock = true,
        requireSetupId = false
)
public class MobModifiersOverride extends ScriptableObject {

    public PerceptionConfig perception = new PerceptionConfig();
    public CombatConfig combat = new CombatConfig();

    @HnsProperty(value = "priority", scope = PropertyScope.SETUP_ONLY, required = true)
    public Integer priority;

    public Map<String, String> stances = new HashMap<>();

    @HnsProperty(value = "modifiers", scope = PropertyScope.SETUP_ONLY, required = true)
    public List<String> modifiers = new ArrayList<>();

    @Override
    public ScriptEventCapability getEventCapability() {
        return ScriptEventCapability.NONE;
    }

    public static class CombatConfig {
        @HnsProperty("attack_range")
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
        @HnsProperty("windup_ticks")
        public Integer windupTicks = null;

        private static List<WeaponComboStep> parseMovesetArray(JsonArray arr) {
            List<WeaponComboStep> list = new ArrayList<>();
            HnsComponentSchema<WeaponComboStep> stepSchema = HnsComponentSchema.of(WeaponComboStep.class);
            for (JsonElement el : arr) {
                if (el != null && el.isJsonObject()) {
                    list.add(stepSchema.instantiateAndPopulate(el.getAsJsonObject(), null));
                }
            }
            return list;
        }

        @HnsPostLoad
        private void parseNestedCombatBlocks(JsonObject json) {
            if (json == null) {
                return;
            }
            if (json.has("parry_window") && json.get("parry_window").isJsonObject()) {
                JsonObject parry = json.getAsJsonObject("parry_window");
                if (parry.has("start_tick")) this.parryStartTick = parry.get("start_tick").getAsInt();
                if (parry.has("end_tick")) this.parryEndTick = parry.get("end_tick").getAsInt();
            }
            if (json.has("moveset")) {
                JsonElement movesetEl = json.get("moveset");
                if (movesetEl.isJsonArray()) {
                    this.unarmedMoveset = parseMovesetArray(movesetEl.getAsJsonArray());
                    this.moveset = this.unarmedMoveset;
                } else if (movesetEl.isJsonObject()) {
                    JsonObject movesetObj = movesetEl.getAsJsonObject();
                    for (String key : movesetObj.keySet()) {
                        JsonElement val = movesetObj.get(key);
                        if (key.equals("unarmed") && val.isJsonArray()) {
                            this.unarmedMoveset = parseMovesetArray(val.getAsJsonArray());
                            this.moveset = this.unarmedMoveset;
                        } else if (key.equals("one_handed") && val.isJsonObject()) {
                            JsonObject oh = val.getAsJsonObject();
                            if (oh.has("single") && oh.get("single").isJsonArray()) {
                                this.oneHandedSingle = parseMovesetArray(oh.getAsJsonArray("single"));
                            }
                            if (oh.has("dual") && oh.get("dual").isJsonArray()) {
                                this.oneHandedDual = parseMovesetArray(oh.getAsJsonArray("dual"));
                            }
                        } else if (key.equals("two_handed") && val.isJsonArray()) {
                            this.twoHanded = parseMovesetArray(val.getAsJsonArray());
                        } else if (val.isJsonArray()) {
                            this.overrides.put(key, parseMovesetArray(val.getAsJsonArray()));
                        }
                    }
                }
            }
        }
    }

    public static class PerceptionConfig {
        @HnsProperty("hasTrueSight")
        public Boolean hasTrueSight = null;

        @HnsProperty("visualAccuracy")
        public Double visualAccuracy = null;
        @HnsProperty("auditiveAccuracy")
        public Double auditiveAccuracy = null;

        @HnsProperty("lightSensibility")
        public Float lightSensibility = null;
        @HnsProperty("fieldOfView")
        public Integer fieldOfView = null;

        @HnsProperty("listeningRange")
        public Integer listeningRange = null;
        @HnsProperty("visionRange")
        public Integer visionRange = null;

        @HnsProperty("packTactics")
        public Boolean packTactics = null;
        @HnsProperty("canSearch")
        public Boolean canSearch = null;
        @HnsProperty("canLookAround")
        public Boolean canLookAround = null;
        @HnsProperty("canSwitchTargets")
        public Boolean canSwitchTargets = null;

        @HnsProperty("rangedAttackRange")
        public Float rangedAttackRange = null;
    }
}
