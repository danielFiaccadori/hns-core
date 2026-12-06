package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.components.ResourceCostSpec;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.enums.UsedHand;
import net.dndats.hackersandslashers.utils.helper.CombatSoundHelper;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.exception.HnsParseException;
import net.dndats.hnscript.scripting.ast.ActionParams;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.events.CombatEventTrigger;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.parser.HnsExtensionParser;
import net.dndats.hnscript.scripting.parser.ScriptStatementParser;
import net.dndats.hnscript.scripting.parser.ScriptSymbolTable;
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

    @HnsProperty("requiredLevel")
    public Integer requiredLevel = 0;

    @HnsProperty("attack")
    public String moveId;

    @HnsProperty("attackCrit")
    public String moveCritId;

    @HnsProperty("hitType")
    public HitType hitType = null;
    public Map<String, List<SoundLayer>> sounds = new HashMap<>();

    @HnsProperty("sounds")
    private transient JsonElement soundsElement = null;

    @HnsProperty("swingSound")
    private transient JsonElement swingSound = null;

    @HnsProperty("impactSound")
    private transient JsonElement impactSound = null;

    @HnsProperty("chargeSound")
    private transient JsonElement chargeSound = null;

    @HnsProperty("releaseSound")
    private transient JsonElement releaseSound = null;

    @HnsProperty("damageMultiplier")
    public Float damageMultiplier;

    @HnsProperty("knockbackMultiplier")
    public Float knockbackMultiplier;

    @HnsProperty("haste")
    public Float haste;

    @HnsProperty("usedHand")
    public UsedHand usedHand;

    @HnsProperty("weaponVfx")
    public WeaponTrailOverride weaponVfx;

    @HnsProperty("attackRange")
    public Float mobAttackRange;

    public String chargeAnimation;

    @HnsProperty("chargeAnimation")
    private transient JsonElement rawChargeAnimation = null;

    @HnsProperty("chargeAnimationFp")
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

    @HnsProperty("isRootMotion")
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

    public ResourceCostSpec costSpec = ResourceCostSpec.EMPTY;

    @HnsProperty("cost")
    private transient JsonObject rawCostJson = null;

    @HnsProperty("tag")
    public String tag;

    @HnsProperty("respectCooldown")
    public Boolean respectCooldown;

    @HnsProperty("isCrit")
    public Boolean isCrit = null;

    @HnsProperty("isPowerAttack")
    public Boolean isPowerAttack = null;

    public Map<String, Map<String, JsonObject>> events = new HashMap<>();

    @HnsProperty("events")
    private transient JsonObject rawEventsJson = null;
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
        return this.costSpec != null ? this.costSpec : ResourceCostSpec.EMPTY;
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
        String attack = params.getString("attack", null);
        if (attack != null && !attack.isBlank()) {
            this.moveId = attack;
        }
        String attackCrit = params.getString("attackCrit", null);
        if (attackCrit != null && !attackCrit.isBlank()) {
            this.moveCritId = attackCrit;
        }
        String rawHitType = params.getString("hitType", null);
        if (rawHitType != null && !rawHitType.isBlank()) {
            this.hitType = HitType.fromString(rawHitType);
        }
        if (params.has("damageMultiplier")) {
            double dmgMult = params.getDouble("damageMultiplier", Double.NaN);
            if (Double.isFinite(dmgMult)) {
                this.damageMultiplier = (float) dmgMult;
            }
        }
        if (params.has("knockbackMultiplier")) {
            double kbMult = params.getDouble("knockbackMultiplier", Double.NaN);
            if (Double.isFinite(kbMult)) {
                this.knockbackMultiplier = (float) kbMult;
            }
        }
        if (params.has("haste")) {
            double hasteVal = params.getDouble("haste", Double.NaN);
            if (Double.isFinite(hasteVal)) {
                this.haste = (float) hasteVal;
            }
        }
        String rawHand = params.getString("usedHand", null);
        if (rawHand != null && !rawHand.isBlank()) {
            this.usedHand = UsedHand.valueOf(rawHand.trim().toUpperCase(Locale.ROOT));
        }
        if (params.has("attackRange")) {
            double range = params.getDouble("attackRange", Double.NaN);
            if (Double.isFinite(range) && range > 0.0) {
                this.mobAttackRange = (float) range;
            }
        }
        if (params.has("dashImpulseStrength")) {
            double dash = params.getDouble("dashImpulseStrength", Double.NaN);
            if (Double.isFinite(dash)) {
                this.dashImpulseStrength = (float) dash;
            }
        }
        if (params.has("jumpImpulseStrength")) {
            double jump = params.getDouble("jumpImpulseStrength", Double.NaN);
            if (Double.isFinite(jump)) {
                this.jumpImpulseStrength = (float) jump;
            }
        }
        if (params.has("isRootMotion")) {
            this.isRootMotion = params.getBoolean("isRootMotion", false);
        }
        if (params.has("autoKickoff")) {
            this.autoKickoff = params.getBoolean("autoKickoff", false);
        }
        ActionParams costParams = params.getObject("cost");
        if (costParams != null) {
            this.costSpec = ResourceCostSpec.fromCostJson(costParams.toJsonObject());
        }
        String stepTag = params.getString("tag", null);
        if (stepTag != null) {
            this.tag = stepTag;
        }
        if (params.has("respectCooldown")) {
            this.respectCooldown = params.getBoolean("respectCooldown", true);
        }
        if (params.has("isCrit")) {
            this.isCrit = params.getBoolean("isCrit", false);
        }
        if (params.has("isPowerAttack")) {
            this.isPowerAttack = params.getBoolean("isPowerAttack", false);
        }
    }

    @HnsPostLoad
    private void onLoad(JsonObject obj) {
        if (obj == null) {
            return;
        }

        CombatSoundHelper.populateCombatSoundLayers(obj, this.sounds);

        if (this.rawChargeAnimation != null && !this.rawChargeAnimation.isJsonNull()) {
            if (this.rawChargeAnimation.isJsonPrimitive()) {
                this.chargeAnimation = this.rawChargeAnimation.getAsString();
            } else if (this.rawChargeAnimation.isJsonObject()) {
                JsonObject chargeObj = this.rawChargeAnimation.getAsJsonObject();
                if (chargeObj.has("thirdPerson")) this.chargeAnimation = chargeObj.get("thirdPerson").getAsString();
                if (chargeObj.has("firstPerson")) this.chargeAnimationFp = chargeObj.get("firstPerson").getAsString();
            }
        }

        if (this.rawCostJson != null) {
            this.costSpec = ResourceCostSpec.fromCostJson(this.rawCostJson);
        }

        if (this.rawEventsJson != null) {
            parseStepEvents(this.rawEventsJson);
        }

        if (this.hitType == null && this.moveId != null) {
            this.hitType = HitType.inferFromMoveId(this.moveId);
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
                            hnsSource, hnsLine, hnsCol, trigger, ScriptEventCapability.BIDIRECTIONAL, symbolTable);
                    getEventBlocks().put(eventName, compiled);
                } catch (HnsParseException e) {
                    HackersAndSlashers.LOGGER.error("Failed to compile step event '{}': {}", eventName, e.getMessage());
                }
            }
        }
    }
}