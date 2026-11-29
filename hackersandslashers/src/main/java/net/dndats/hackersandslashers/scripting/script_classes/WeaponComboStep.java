package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.components.ResourceCostSpec;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.enums.UsedHand;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.scripting.ast.ActionParams;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.events.CombatEventTrigger;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.parser.HnsExtensionParser;
import net.dndats.hnscript.scripting.parser.ScriptStatementParser;
import net.dndats.hnscript.scripting.parser.ScriptSymbolTable;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.utils.helper.CombatEventParser;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Represents a single combo step (an attack) in a weapon's combo sequence.
 * This structure is nested inside the "combos" or "dualCombos" array of a weapon preset JSON.
 *
 * <p><b>JSON Example:</b></p>
 * <pre>
 * {
 *   "attack": "hackersandslashers:hnsattack_one_handed_leftswing",
 *   "damage_multiplier": 1.0,
 *   "haste": 1.5,
 *   "used_hand": "RIGHT",
 *   "sounds": [
 *     {
 *       "sound": "hackersandslashers:base_whoosh",
 *       "pitch": 0.8,
 *       "volume": 1.0
 *     }
 *   ]
 * }
 * </pre>
 */
public class WeaponComboStep {

    @HnsProperty("required_level")
    public Integer requiredLevel = 0;

    @HnsProperty("attack")
    public String moveId;

    @HnsProperty("attack_crit")
    public String moveCritId;

    public HitType hitType = null;
    public Map<String, List<SoundLayer>> sounds = new HashMap<>();

    @HnsProperty(value = "damage_multiplier", aliases = {"damageMultiplier"})
    public Float damageMultiplier;

    @HnsProperty("knockback_multiplier")
    public Float knockbackMultiplier;

    @HnsProperty("haste")
    public Float haste;

    @HnsProperty("used_hand")
    public UsedHand usedHand;

    @HnsProperty("weaponVfx")
    public WeaponTrailOverride weaponVfx;

    @HnsProperty(value = "attack_range", aliases = {"mobAttackRange"})
    public Float mobAttackRange;

    public String chargeAnimation;

    @HnsProperty("charge_animation_fp")
    public String chargeAnimationFp;

    /**
     * Resolves the charge animation based on camera perspective.
     *
     * @param isFirstPerson Whether the camera is currently in first-person view.
     * @return The animation ID to play, falling back to third-person if first-person is not defined.
     */
    public String getChargeAnimation(boolean isFirstPerson) {
        if (isFirstPerson) {
            return chargeAnimationFp;
        }
        return chargeAnimation;
    }

    // Power Attack / Grapple Attack specific attributes
    // chargeSound, releaseSound are now migrated to sounds map
    @HnsProperty("dashImpulseStrength")
    public Float dashImpulseStrength;

    @HnsProperty("jumpImpulseStrength")
    public Float jumpImpulseStrength;

    @HnsProperty(value = "isRootMotion", aliases = {"rootMotion", "root_motion"})
    public Boolean isRootMotion = null;

    public static class MovespeedReductionData {
        @HnsProperty("preAttack")
        public float preAttack = 0.0f;

        @HnsProperty("duringAttack")
        public float duringAttack = 0.0f;

        @HnsProperty("postAttack")
        public float postAttack = 0.0f;

        public static MovespeedReductionData defaultReduction() {
            MovespeedReductionData data = new MovespeedReductionData();
            data.duringAttack = 0.9f;
            return data;
        }

        @HnsPostLoad
        private void bindPrimitiveReduction(JsonElement el) {
            if (el != null && el.isJsonPrimitive()) {
                this.duringAttack = el.getAsFloat();
            }
        }
    }

    @HnsProperty("attackMovespeedReduction")
    public MovespeedReductionData attackMovespeedReduction;

    @HnsProperty("autoKickoff")
    public Boolean autoKickoff;

    @HnsProperty("energyCost")
    public Float energyCost;

    public ResourceCostSpec costSpec = ResourceCostSpec.EMPTY;

    @HnsProperty("tag")
    public String tag;

    @HnsProperty(value = "respectCooldown", aliases = {"respect_cooldown"})
    public Boolean respectCooldown;

    @HnsProperty(value = "isCrit", aliases = {"is_crit", "crit"})
    public Boolean isCrit = null;

    @HnsProperty(value = "isPowerAttack", aliases = {"is_power_attack", "power"})
    public Boolean isPowerAttack = null;

    public Map<String, Map<String, JsonObject>> events = new HashMap<>();
    public transient Map<String, ScriptEventBlock> eventBlocks = new HashMap<>();

    @HnsProperty("onPowerAttack")
    public WeaponComboStep onPowerAttack;

    /**
     * Checks whether this combo step carries compiled procedural {@link ScriptEventBlock}s.
     *
     * @return {@code true} if at least one compiled event block is present.
     */
    public boolean hasEventBlocks() {
        return this.eventBlocks != null && !this.eventBlocks.isEmpty();
    }

    /**
     * Returns the compiled procedural event blocks attached to this combo step.
     *
     * @return Map of event trigger names to compiled {@link ScriptEventBlock}s.
     */
    public Map<String, ScriptEventBlock> getEventBlocks() {
        if (this.eventBlocks == null) {
            this.eventBlocks = new HashMap<>();
        }
        return this.eventBlocks;
    }

    public ResourceCostSpec resolveEffectiveCostSpec() {
        double legacy = this.energyCost != null ? this.energyCost : 0.0;
        return ResourceCostSpec.combineWithLegacyEnergy(this.costSpec, legacy);
    }

    /**
     * Resolves an effective copy of this combo step inheriting defaults from the referenced
     * {@link MoveDefinition} ({@code hitType}, {@code weaponVfx}, {@code isRootMotion}, and any missing sound layers)
     * without mutating either object.
     *
     * @param move Resolved move definition (may be {@code null}).
     * @return A shallow-resolved {@link WeaponComboStep} combining step overrides with move defaults.
     */
    public WeaponComboStep withMoveDefaults(MoveDefinition move) {
        if (move == null) {
            return this;
        }
        WeaponComboStep resolved = new WeaponComboStep();
        resolved.requiredLevel = this.requiredLevel;
        resolved.moveId = this.moveId;
        resolved.moveCritId = this.moveCritId;
        resolved.hitType = this.hitType != null ? this.hitType : move.hitType;
        resolved.damageMultiplier = this.damageMultiplier;
        resolved.knockbackMultiplier = this.knockbackMultiplier;
        resolved.haste = this.haste;
        resolved.usedHand = this.usedHand;
        resolved.weaponVfx = this.weaponVfx != null ? this.weaponVfx : move.weaponVfx;
        resolved.mobAttackRange = this.mobAttackRange;
        resolved.chargeAnimation = this.chargeAnimation;
        resolved.chargeAnimationFp = this.chargeAnimationFp;
        resolved.dashImpulseStrength = this.dashImpulseStrength;
        resolved.jumpImpulseStrength = this.jumpImpulseStrength;
        resolved.isRootMotion = this.isRootMotion != null ? this.isRootMotion : move.isRootMotion;
        resolved.attackMovespeedReduction = this.attackMovespeedReduction;
        resolved.autoKickoff = this.autoKickoff;
        resolved.energyCost = this.energyCost;
        resolved.costSpec = this.costSpec;
        resolved.tag = this.tag;
        resolved.respectCooldown = this.respectCooldown;
        resolved.isCrit = this.isCrit;
        resolved.isPowerAttack = this.isPowerAttack;
        resolved.events = this.events;
        resolved.eventBlocks = this.eventBlocks;
        resolved.onPowerAttack = this.onPowerAttack;

        resolved.sounds = new HashMap<>();
        if (move.sounds != null) {
            move.sounds.forEach((k, v) -> resolved.sounds.put(k, new ArrayList<>(v)));
        }
        if (this.sounds != null) {
            this.sounds.forEach((k, v) -> {
                if (v != null && !v.isEmpty()) {
                    resolved.sounds.put(k, new ArrayList<>(v));
                }
            });
        }
        return resolved;
    }

    /**
     * Creates a shallow mutable copy of this combo step so runtime {@code modifyComboStep} overrides
     * never mutate shared FightStyle definitions.
     *
     * @return Freshly copied {@link WeaponComboStep}.
     */
    public WeaponComboStep copyShallow() {
        WeaponComboStep copy = new WeaponComboStep();
        copy.requiredLevel = this.requiredLevel;
        copy.moveId = this.moveId;
        copy.moveCritId = this.moveCritId;
        copy.hitType = this.hitType;
        copy.damageMultiplier = this.damageMultiplier;
        copy.knockbackMultiplier = this.knockbackMultiplier;
        copy.haste = this.haste;
        copy.usedHand = this.usedHand;
        copy.weaponVfx = this.weaponVfx;
        copy.mobAttackRange = this.mobAttackRange;
        copy.chargeAnimation = this.chargeAnimation;
        copy.chargeAnimationFp = this.chargeAnimationFp;
        copy.dashImpulseStrength = this.dashImpulseStrength;
        copy.jumpImpulseStrength = this.jumpImpulseStrength;
        copy.isRootMotion = this.isRootMotion;
        copy.attackMovespeedReduction = this.attackMovespeedReduction;
        copy.autoKickoff = this.autoKickoff;
        copy.energyCost = this.energyCost;
        copy.costSpec = this.costSpec;
        copy.tag = this.tag;
        copy.respectCooldown = this.respectCooldown;
        copy.isCrit = this.isCrit;
        copy.isPowerAttack = this.isPowerAttack;
        copy.events = this.events;
        copy.eventBlocks = this.eventBlocks;
        copy.onPowerAttack = this.onPowerAttack;
        copy.sounds = new HashMap<>();
        if (this.sounds != null) {
            this.sounds.forEach((k, v) -> copy.sounds.put(k, v != null ? new ArrayList<>(v) : new ArrayList<>()));
        }
        return copy;
    }

    /**
     * Applies partial overrides from {@code modifyComboStep} onto this step instance,
     * preserving every field not explicitly specified in {@code params}.
     *
     * @param params Parameter block from {@code modifyComboStep { ... }}.
     */
    public void applyActionParams(ActionParams params) {
        if (params == null) {
            return;
        }
        String attack = params.getFirstString(null, "attack", "moveId", "move_id");
        if (attack != null && !attack.isBlank()) {
            this.moveId = attack;
        }
        String attackCrit = params.getFirstString(null, "attack_crit", "attackCrit", "moveCritId", "move_crit_id");
        if (attackCrit != null && !attackCrit.isBlank()) {
            this.moveCritId = attackCrit;
        }
        String rawHitType = params.getFirstString(null, "hitType", "hit_type");
        if (rawHitType != null && !rawHitType.isBlank()) {
            this.hitType = HitType.fromString(rawHitType);
        }
        Double dmgMult = params.getFirstDouble("damage_multiplier", "damageMultiplier", "multiplier", "scale", "factor");
        if (dmgMult != null && Double.isFinite(dmgMult)) {
            this.damageMultiplier = dmgMult.floatValue();
        }
        Double kbMult = params.getFirstDouble("knockback_multiplier", "knockbackMultiplier");
        if (kbMult != null && Double.isFinite(kbMult)) {
            this.knockbackMultiplier = kbMult.floatValue();
        }
        Double hasteVal = params.getFirstDouble("haste");
        if (hasteVal != null && Double.isFinite(hasteVal)) {
            this.haste = hasteVal.floatValue();
        }
        String rawHand = params.getFirstString(null, "used_hand", "usedHand");
        if (rawHand != null && !rawHand.isBlank()) {
            this.usedHand = UsedHand.valueOf(rawHand.trim().toUpperCase(Locale.ROOT));
        }
        Double range = params.getFirstDouble("attack_range", "mobAttackRange");
        if (range != null && Double.isFinite(range) && range > 0.0) {
            this.mobAttackRange = range.floatValue();
        }
        Double dash = params.getFirstDouble("dashImpulseStrength", "dash_impulse_strength");
        if (dash != null && Double.isFinite(dash)) {
            this.dashImpulseStrength = dash.floatValue();
        }
        Double jump = params.getFirstDouble("jumpImpulseStrength", "jump_impulse_strength");
        if (jump != null && Double.isFinite(jump)) {
            this.jumpImpulseStrength = jump.floatValue();
        }
        if (params.has("isRootMotion") || params.has("rootMotion") || params.has("root_motion")) {
            this.isRootMotion = params.getFirstBoolean(false, "isRootMotion", "rootMotion", "root_motion");
        }
        if (params.has("autoKickoff") || params.has("auto_kickoff")) {
            this.autoKickoff = params.getFirstBoolean(false, "autoKickoff", "auto_kickoff");
        }
        Double energy = params.getFirstDouble("energyCost", "energy_cost");
        if (energy != null && Double.isFinite(energy)) {
            this.energyCost = energy.floatValue();
        }
        String stepTag = params.getFirstString(null, "tag");
        if (stepTag != null) {
            this.tag = stepTag;
        }
        if (params.has("respectCooldown") || params.has("respect_cooldown")) {
            this.respectCooldown = params.getFirstBoolean(true, "respectCooldown", "respect_cooldown");
        }
        if (params.has("isCrit") || params.has("is_crit") || params.has("crit") || params.has("critical")) {
            this.isCrit = params.getFirstBoolean(false, "isCrit", "is_crit", "crit", "critical");
        }
        if (params.has("isPowerAttack") || params.has("is_power_attack") || params.has("power")) {
            this.isPowerAttack = params.getFirstBoolean(false, "isPowerAttack", "is_power_attack", "power");
        }
    }

    @HnsPostLoad
    private void onLoad(JsonObject obj) {
        if (obj == null) {
            return;
        }
        if (obj.has("hitType") && obj.get("hitType").isJsonPrimitive()) {
            this.hitType = HitType.fromString(obj.get("hitType").getAsString());
        } else if (obj.has("hit_type") && obj.get("hit_type").isJsonPrimitive()) {
            this.hitType = HitType.fromString(obj.get("hit_type").getAsString());
        }

        SoundLayer.populateSoundLayers(obj, this.sounds);

        if (obj.has("charge_animation")) {
            JsonElement chargeElem = obj.get("charge_animation");
            if (chargeElem.isJsonPrimitive()) {
                this.chargeAnimation = chargeElem.getAsString();
            } else if (chargeElem.isJsonObject()) {
                JsonObject chargeObj = chargeElem.getAsJsonObject();
                if (chargeObj.has("third_person")) this.chargeAnimation = chargeObj.get("third_person").getAsString();
                if (chargeObj.has("first_person")) this.chargeAnimationFp = chargeObj.get("first_person").getAsString();
            }
        }
        if (obj.has("charge_animation_fp") && obj.get("charge_animation_fp").isJsonPrimitive()) {
            this.chargeAnimationFp = obj.get("charge_animation_fp").getAsString();
        }

        if (obj.has("cost") && obj.get("cost").isJsonObject()) {
            this.costSpec = ResourceCostSpec.fromCostJson(obj.getAsJsonObject("cost"));
            if (this.energyCost == null) {
                double extracted = this.costSpec.extractEnergyCost();
                if (extracted > 0.0) {
                    this.energyCost = (float) extracted;
                }
            }
        }

        if (obj.has("events") && obj.get("events").isJsonObject()) {
            parseStepEvents(obj.getAsJsonObject("events"));
        }

        if (this.hitType == null && this.moveId != null) {
            this.hitType = HitType.inferFromMoveId(this.moveId);
        }
        if (this.isPowerAttack == null) {
            if (obj.has("isPowerAttack") && obj.get("isPowerAttack").isJsonPrimitive()) {
                this.isPowerAttack = obj.get("isPowerAttack").getAsBoolean();
            } else if (obj.has("is_power_attack") && obj.get("is_power_attack").isJsonPrimitive()) {
                this.isPowerAttack = obj.get("is_power_attack").getAsBoolean();
            } else if (obj.has("power") && obj.get("power").isJsonPrimitive()) {
                this.isPowerAttack = obj.get("power").getAsBoolean();
            }
        }
    }

    private void parseStepEvents(JsonObject eventsObj) {
        for (String eventName : eventsObj.keySet()) {
            if (!eventsObj.get(eventName).isJsonObject()) {
                continue;
            }
            JsonObject eventActionsObj = eventsObj.getAsJsonObject(eventName);
            Map<String, JsonObject> actions = new HashMap<>();
            String hnsSource = null;
            int hnsLine = 1;
            int hnsCol = 1;
            Map<String, String> serializedSymbols = new HashMap<>();
            for (String actionName : eventActionsObj.keySet()) {
                JsonElement actionElem = eventActionsObj.get(actionName);
                if (HnsExtensionParser.HNS_EVENT_SOURCE_KEY.equals(actionName) && actionElem.isJsonPrimitive()) {
                    hnsSource = actionElem.getAsString();
                } else if (HnsExtensionParser.HNS_EVENT_LINE_KEY.equals(actionName) && actionElem.isJsonPrimitive()) {
                    hnsLine = actionElem.getAsInt();
                } else if (HnsExtensionParser.HNS_EVENT_COL_KEY.equals(actionName) && actionElem.isJsonPrimitive()) {
                    hnsCol = actionElem.getAsInt();
                } else if (HnsExtensionParser.HNS_EVENT_SYMBOLS_KEY.equals(actionName) && actionElem.isJsonObject()) {
                    JsonObject symObj = actionElem.getAsJsonObject();
                    for (String varName : symObj.keySet()) {
                        JsonElement kindElem = symObj.get(varName);
                        if (kindElem != null && kindElem.isJsonPrimitive()) {
                            serializedSymbols.put(varName, kindElem.getAsString());
                        }
                    }
                } else if (actionElem != null && actionElem.isJsonObject()) {
                    actions.put(actionName, actionElem.getAsJsonObject());
                }
            }
            this.events.put(eventName, actions);
            if (hnsSource != null) {
                try {
                    CombatEventTrigger trigger = CombatEventParser.parse(eventName);
                    ScriptSymbolTable symbolTable = ScriptSymbolTable.fromSerializedKinds(serializedSymbols);
                    ScriptEventBlock compiled = ScriptStatementParser.parseEventBlock(
                            hnsSource, hnsLine, hnsCol, trigger, ScriptEventCapability.COMBAT_AND_VISUAL, symbolTable);
                    getEventBlocks().put(eventName, compiled);
                } catch (HnsExtensionParser.HnsParseException e) {
                    HackersAndSlashers.LOGGER.error("Failed to compile step event '{}': {}", eventName, e.getMessage());
                }
            }
        }
    }
}