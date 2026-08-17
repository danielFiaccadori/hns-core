package net.dndats.hackersandslashers.datapacks.models;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.datapacks.enums.UsedHand;

/**
 * Represents the data and modifiers for a weapon's charged attack (Power Attack).
 * This structure is nested inside the "powerAttack" key of a weapon preset JSON (WeaponStatOverride).
 *
 * <p><b>JSON Example:</b></p>
 * <pre>
 * "powerAttack": {
 *   "single_handed_charge": "hackersandslashers:hnsattack_power_charge",
 *   "single_handed_attack": "hackersandslashers:hnsattack_power_release",
 *   "used_hand": "RIGHT",
 *   "release_sound": "hackersandslashers:heavy_power_attack",
 *   "max_damage_multiplier": 2.5
 * }
 * </pre>
 */
public class PowerAttackData {

    public String singleHandedCharge;
    public String doubleHandedCharge;
    public String singleHandedAttack;
    public String doubleHandedAttack;
    public String chargeSound;
    public String releaseSound;
    public UsedHand usedHand;
    public String trailParticle;
    public String impactSound;

    public Float maxDamageMultiplier = 2.0F;
    public Float releaseMovespeedBoost = 1.0F;
    public Float boostDuration = 0.0F;
    
    public Float chargeMovespeedReduction = 0.5F;
    public Float dashImpulseStrength = 0.0F;
    public Float jumpImpulseStrength = 0.0F;
    public Boolean triggerOnFall = false;
    public Float fallAttackThreshold = 2.0F;

    public static PowerAttackData fromJson(JsonObject obj) {
        PowerAttackData powerAttackData = new PowerAttackData();
        if (obj.has("single_handed_charge")) powerAttackData.singleHandedCharge = obj.get("single_handed_charge").getAsString();
        if (obj.has("double_handed_charge")) powerAttackData.doubleHandedCharge = obj.get("double_handed_charge").getAsString();
        if (obj.has("single_handed_attack")) powerAttackData.singleHandedAttack = obj.get("single_handed_attack").getAsString();
        if (obj.has("double_handed_attack")) powerAttackData.doubleHandedAttack = obj.get("double_handed_attack").getAsString();
        if (obj.has("used_hand")) powerAttackData.usedHand = UsedHand.valueOf(obj.get("used_hand").getAsString().toUpperCase());
        if (obj.has("charge_sound")) powerAttackData.chargeSound = obj.get("charge_sound").getAsString();
        if (obj.has("release_sound")) powerAttackData.releaseSound = obj.get("release_sound").getAsString();
        if (obj.has("max_damage_multiplier")) powerAttackData.maxDamageMultiplier = obj.get("max_damage_multiplier").getAsFloat();
        if (obj.has("release_movespeed_boost")) powerAttackData.releaseMovespeedBoost = obj.get("release_movespeed_boost").getAsFloat();
        if (obj.has("boost_duration")) powerAttackData.boostDuration = obj.get("boost_duration").getAsFloat();
        if (obj.has("charge_movespeed_reduction")) powerAttackData.chargeMovespeedReduction = obj.get("charge_movespeed_reduction").getAsFloat();
        if (obj.has("dash_impulse_strength")) powerAttackData.dashImpulseStrength = obj.get("dash_impulse_strength").getAsFloat();
        if (obj.has("jump_impulse_strength")) powerAttackData.jumpImpulseStrength = obj.get("jump_impulse_strength").getAsFloat();
        if (obj.has("trigger_on_fall")) powerAttackData.triggerOnFall = obj.get("trigger_on_fall").getAsBoolean();
        if (obj.has("fall_attack_threshold")) powerAttackData.fallAttackThreshold = obj.get("fall_attack_threshold").getAsFloat();
        if (obj.has("trailParticle")) powerAttackData.trailParticle = obj.get("trailParticle").getAsString();
        if (obj.has("impact_sound")) powerAttackData.impactSound = obj.get("impact_sound").getAsString();
        return powerAttackData;
    }
}
