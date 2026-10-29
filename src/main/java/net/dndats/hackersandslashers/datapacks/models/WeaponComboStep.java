package net.dndats.hackersandslashers.datapacks.models;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.datapacks.enums.UsedHand;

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

    public Integer requiredLevel = 0;
    public String moveId;
    public String moveCritId;
    public java.util.Map<String, java.util.List<SoundLayer>> sounds = new java.util.HashMap<>();
    public Float damageMultiplier;
    public Float knockbackMultiplier;
    public Float haste;
    public UsedHand usedHand;
    public WeaponTrailOverride trailParticle;
    public Float mobAttackRange;
    public String chargeAnimation;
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
    public Float dashImpulseStrength;
    public Float jumpImpulseStrength;
    public static class MovespeedReductionData {
        public float preAttack = 0.0f;
        public float duringAttack = 0.0f;
        public float postAttack = 0.0f;

        public static MovespeedReductionData defaultReduction() {
            MovespeedReductionData data = new MovespeedReductionData();
            data.duringAttack = 0.9f;
            return data;
        }

        public static MovespeedReductionData fromJson(com.google.gson.JsonElement el) {
            MovespeedReductionData data = new MovespeedReductionData();
            if (el.isJsonPrimitive()) {
                data.duringAttack = el.getAsFloat();
            } else if (el.isJsonObject()) {
                JsonObject obj = el.getAsJsonObject();
                if (obj.has("preAttack")) data.preAttack = obj.get("preAttack").getAsFloat();
                if (obj.has("duringAttack")) data.duringAttack = obj.get("duringAttack").getAsFloat();
                if (obj.has("postAttack")) data.postAttack = obj.get("postAttack").getAsFloat();
            }
            return data;
        }
    }

    public MovespeedReductionData attackMovespeedReduction;
    public Boolean autoKickoff;
    public Float energyCost;
    public java.util.Map<String, java.util.Map<String, JsonObject>> attackEvents = new java.util.HashMap<>();
    
    public WeaponComboStep onPowerAttack;

    public static WeaponComboStep fromJson(JsonObject obj) {
        WeaponComboStep step = new WeaponComboStep();
        if (obj.has("required_level")) step.requiredLevel = obj.get("required_level").getAsInt();
        if (obj.has("attack")) step.moveId = obj.get("attack").getAsString();
        if (obj.has("attack_crit")) step.moveCritId = obj.get("attack_crit").getAsString();
        if (obj.has("attack_sound")) {
            java.util.List<SoundLayer> swingSounds = step.sounds.computeIfAbsent("swing", k -> new java.util.ArrayList<>());
            swingSounds.add(new SoundLayer(obj.get("attack_sound").getAsString(), 1.0f, 1.0f));
        }
        
        if (obj.has("impact_sound")) {
            java.util.List<SoundLayer> impactSounds = step.sounds.computeIfAbsent("impact", k -> new java.util.ArrayList<>());
            impactSounds.add(new SoundLayer(obj.get("impact_sound").getAsString(), 1.0f, 1.0f));
        }

        if (obj.has("sounds")) {
            com.google.gson.JsonElement soundsEl = obj.get("sounds");
            if (soundsEl.isJsonArray()) {
                // Fallback for old swing sounds array
                java.util.List<SoundLayer> swingSounds = step.sounds.computeIfAbsent("swing", k -> new java.util.ArrayList<>());
                for (com.google.gson.JsonElement el : soundsEl.getAsJsonArray()) {
                    swingSounds.add(SoundLayer.fromJson(el.getAsJsonObject()));
                }
            } else if (soundsEl.isJsonObject()) {
                // New format: "sounds": { "swing": [...], "impact": [...] }
                JsonObject soundsObj = soundsEl.getAsJsonObject();
                for (String key : soundsObj.keySet()) {
                    java.util.List<SoundLayer> layerList = step.sounds.computeIfAbsent(key, k -> new java.util.ArrayList<>());
                    com.google.gson.JsonArray arr = soundsObj.getAsJsonArray(key);
                    for (com.google.gson.JsonElement el : arr) {
                        layerList.add(SoundLayer.fromJson(el.getAsJsonObject()));
                    }
                }
            }
        }
        if (obj.has("used_hand")) step.usedHand = UsedHand.valueOf(obj.get("used_hand").getAsString().toUpperCase());
        if (obj.has("damage_multiplier")) step.damageMultiplier = obj.get("damage_multiplier").getAsFloat();
        if (obj.has("knockback_multiplier")) step.knockbackMultiplier = obj.get("knockback_multiplier").getAsFloat();
        if (obj.has("haste")) step.haste = obj.get("haste").getAsFloat();
        if (obj.has("trailParticle")) step.trailParticle = WeaponTrailOverride.fromJson(obj.get("trailParticle"));
        if (obj.has("attack_range")) step.mobAttackRange = obj.get("attack_range").getAsFloat();
        else if (obj.has("mobAttackRange")) step.mobAttackRange = obj.get("mobAttackRange").getAsFloat();
        
        if (obj.has("charge_animation")) {
            JsonElement chargeElem = obj.get("charge_animation");
            if (chargeElem.isJsonPrimitive()) {
                step.chargeAnimation = chargeElem.getAsString();
            } else if (chargeElem.isJsonObject()) {
                JsonObject chargeObj = chargeElem.getAsJsonObject();
                if (chargeObj.has("third_person")) step.chargeAnimation = chargeObj.get("third_person").getAsString();
                if (chargeObj.has("first_person")) step.chargeAnimationFp = chargeObj.get("first_person").getAsString();
            }
        }
        if (obj.has("charge_animation_fp")) {
            step.chargeAnimationFp = obj.get("charge_animation_fp").getAsString();
        }
        
        if (obj.has("chargeSound")) {
            java.util.List<SoundLayer> chargeSounds = step.sounds.computeIfAbsent("charge", k -> new java.util.ArrayList<>());
            chargeSounds.add(new SoundLayer(obj.get("chargeSound").getAsString(), 1.0f, 1.0f));
        }
        if (obj.has("releaseSound")) {
            java.util.List<SoundLayer> releaseSounds = step.sounds.computeIfAbsent("release", k -> new java.util.ArrayList<>());
            releaseSounds.add(new SoundLayer(obj.get("releaseSound").getAsString(), 1.0f, 1.0f));
        }
        if (obj.has("dashImpulseStrength")) step.dashImpulseStrength = obj.get("dashImpulseStrength").getAsFloat();
        if (obj.has("jumpImpulseStrength")) step.jumpImpulseStrength = obj.get("jumpImpulseStrength").getAsFloat();
        if (obj.has("attackMovespeedReduction")) step.attackMovespeedReduction = MovespeedReductionData.fromJson(obj.get("attackMovespeedReduction"));
        if (obj.has("autoKickoff")) step.autoKickoff = obj.get("autoKickoff").getAsBoolean();
        if (obj.has("energyCost")) step.energyCost = obj.get("energyCost").getAsFloat();
        
        if (obj.has("attackEvents")) {
            JsonObject eventsObj = obj.getAsJsonObject("attackEvents");
            for (String eventName : eventsObj.keySet()) {
                JsonObject eventActionsObj = eventsObj.getAsJsonObject(eventName);
                java.util.Map<String, JsonObject> actions = new java.util.HashMap<>();
                for (String actionName : eventActionsObj.keySet()) {
                    actions.put(actionName, eventActionsObj.getAsJsonObject(actionName));
                }
                step.attackEvents.put(eventName, actions);
            }
        }
        
        if (obj.has("onPowerAttack") && obj.get("onPowerAttack").isJsonObject()) {
            step.onPowerAttack = WeaponComboStep.fromJson(obj.getAsJsonObject("onPowerAttack"));
        }
        
        return step;
    }
}