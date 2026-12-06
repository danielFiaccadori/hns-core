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
 * Represents the root data structure of a mob behavior override script file.
 * Located under {@code data/<modid>/scripts/mob_modifiers/}.
 */
@HnsObject(
        value = "mob_modifiers",
        directory = "scripts/mob_modifiers",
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

    public static class ParryWindowConfig {
        @HnsProperty("startTick")
        public Integer startTick = null;

        @HnsProperty("endTick")
        public Integer endTick = null;
    }

    public static class CombatConfig {
        @HnsProperty("attackRange")
        public Float attackRange = null;

        @HnsProperty("parryWindow")
        public ParryWindowConfig parryWindowConfig = null;

        @HnsProperty("moveset")
        public JsonElement movesetElement = null;

        public Integer parryStartTick = null;
        public Integer parryEndTick = null;

        public List<WeaponComboStep> unarmedMoveset = new ArrayList<>();
        public List<WeaponComboStep> oneHandedSingle = new ArrayList<>();
        public List<WeaponComboStep> oneHandedDual = new ArrayList<>();
        public List<WeaponComboStep> twoHanded = new ArrayList<>();
        public Map<String, List<WeaponComboStep>> overrides = new HashMap<>();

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
            if (this.parryWindowConfig != null) {
                this.parryStartTick = this.parryWindowConfig.startTick;
                this.parryEndTick = this.parryWindowConfig.endTick;
            }
            if (this.movesetElement != null && !this.movesetElement.isJsonNull()) {
                JsonElement movesetEl = this.movesetElement;
                if (movesetEl.isJsonArray()) {
                    this.unarmedMoveset = parseMovesetArray(movesetEl.getAsJsonArray());
                } else if (movesetEl.isJsonObject()) {
                    JsonObject movesetObj = movesetEl.getAsJsonObject();
                    for (String key : movesetObj.keySet()) {
                        JsonElement val = movesetObj.get(key);
                        if (key.equals("unarmed") && val.isJsonArray()) {
                            this.unarmedMoveset = parseMovesetArray(val.getAsJsonArray());
                        } else if (key.equals("oneHanded") && val.isJsonObject()) {
                            JsonObject oh = val.getAsJsonObject();
                            if (oh.has("single") && oh.get("single").isJsonArray()) {
                                this.oneHandedSingle = parseMovesetArray(oh.getAsJsonArray("single"));
                            }
                            if (oh.has("dual") && oh.get("dual").isJsonArray()) {
                                this.oneHandedDual = parseMovesetArray(oh.getAsJsonArray("dual"));
                            }
                        } else if (key.equals("twoHanded") && val.isJsonArray()) {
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
