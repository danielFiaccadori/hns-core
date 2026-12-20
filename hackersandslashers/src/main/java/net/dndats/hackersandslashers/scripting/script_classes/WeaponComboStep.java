package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.components.ResourceCostSpec;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.enums.UsedHand;
import net.dndats.hackersandslashers.utils.helper.CombatSoundHelper;
import net.dndats.hackersandslashers.utils.helper.ScriptNestedEventHelper;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.scripting.ast.ActionParams;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;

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
 *   "weaponSounds": {
 *     "swing": [
 *       {
 *         "sound": "hackersandslashers:base_whoosh",
 *         "pitch": 0.8,
 *         "volume": 1.0
 *       }
 *     ]
 *   }
 * }
 * </pre>
 */
public class WeaponComboStep {

    @HnsProperty("requiredLevel")
    public Integer requiredLevel = 0;

    @HnsProperty("attack")
    public String moveId;

    @HnsProperty("hitType")
    public HitType hitType = null;
    public Map<String, List<SoundLayer>> sounds = new HashMap<>();

    @HnsProperty("weaponSounds")
    private transient JsonElement weaponSoundsElement = null;

    @HnsProperty("damageMultiplier")
    public Float damageMultiplier;

    @HnsProperty("knockbackMultiplier")
    public Float knockbackMultiplier;

    @HnsProperty("haste")
    public Float haste;

    @HnsProperty("usedHand")
    public UsedHand usedHand;

    @HnsProperty("mirror")
    public Boolean mirror = null;

    @HnsProperty("weaponVfx")
    public WeaponTrailOverride weaponVfx;

    @HnsProperty("attackRange")
    public Float mobAttackRange;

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

    public ResourceCostSpec costSpec = ResourceCostSpec.EMPTY;

    @HnsProperty("cost")
    private transient JsonObject rawCostJson = null;

    @HnsProperty("tag")
    public String tag;

    @HnsProperty("sourceAbilityId")
    public String sourceAbilityId;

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
     * {@link MoveDefinition} ({@code hitType}, {@code weaponVfx}, and any missing sound layers)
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
        resolved.hitType = this.hitType != null ? this.hitType : move.hitType;
        resolved.damageMultiplier = this.damageMultiplier;
        resolved.knockbackMultiplier = this.knockbackMultiplier;
        resolved.haste = this.haste;
        resolved.usedHand = this.usedHand;
        resolved.mirror = this.mirror;
        resolved.weaponVfx = this.weaponVfx != null ? this.weaponVfx : move.weaponVfx;
        resolved.mobAttackRange = this.mobAttackRange;
        resolved.attackMovespeedReduction = this.attackMovespeedReduction;
        resolved.costSpec = this.costSpec;
        resolved.tag = this.tag;
        resolved.sourceAbilityId = this.sourceAbilityId;
        resolved.respectCooldown = this.respectCooldown;
        resolved.isCrit = this.isCrit;
        resolved.isPowerAttack = this.isPowerAttack;
        resolved.events = this.events;
        resolved.eventBlocks = this.eventBlocks;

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
        copy.hitType = this.hitType;
        copy.damageMultiplier = this.damageMultiplier;
        copy.knockbackMultiplier = this.knockbackMultiplier;
        copy.haste = this.haste;
        copy.usedHand = this.usedHand;
        copy.mirror = this.mirror;
        copy.weaponVfx = this.weaponVfx;
        copy.mobAttackRange = this.mobAttackRange;
        copy.attackMovespeedReduction = this.attackMovespeedReduction;
        copy.costSpec = this.costSpec;
        copy.tag = this.tag;
        copy.sourceAbilityId = this.sourceAbilityId;
        copy.respectCooldown = this.respectCooldown;
        copy.isCrit = this.isCrit;
        copy.isPowerAttack = this.isPowerAttack;
        copy.events = this.events;
        copy.eventBlocks = this.eventBlocks;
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
        if (params.has("usedHand")) {
            String rawHand = params.getString("usedHand", null);
            if (rawHand != null && !rawHand.isBlank()) {
                this.usedHand = UsedHand.valueOf(rawHand.trim().toUpperCase(Locale.ROOT));
            }
        }
        if (params.has("mirror")) {
            this.mirror = params.getBoolean("mirror", false);
        }
        if (params.has("attackRange")) {
            double range = params.getDouble("attackRange", Double.NaN);
            if (Double.isFinite(range) && range > 0.0) {
                this.mobAttackRange = (float) range;
            }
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

        if (this.rawCostJson != null) {
            this.costSpec = ResourceCostSpec.fromCostJson(this.rawCostJson);
        }

        if (this.rawEventsJson != null) {
            ScriptNestedEventHelper.parseNestedEvents(this.rawEventsJson, this.events, getEventBlocks());
        }

        if (this.hitType == null && this.moveId != null) {
            this.hitType = HitType.inferFromMoveId(this.moveId);
        }
    }
}