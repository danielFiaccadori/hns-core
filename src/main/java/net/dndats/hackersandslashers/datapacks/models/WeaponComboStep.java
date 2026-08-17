package net.dndats.hackersandslashers.datapacks.models;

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

    public String moveId;
    public String attackSound; // Deprecated
    public java.util.List<SoundLayer> sounds = new java.util.ArrayList<>();
    public String impactSound;
    public Float damageMultiplier;
    public Float haste;
    public UsedHand usedHand;
    public String trailParticle;

    public static WeaponComboStep fromJson(JsonObject obj) {
        WeaponComboStep step = new WeaponComboStep();
        if (obj.has("attack")) step.moveId = obj.get("attack").getAsString();
        if (obj.has("attack_sound")) {
            step.attackSound = obj.get("attack_sound").getAsString();
            step.sounds.add(new SoundLayer(step.attackSound, 1.0f, 1.0f));
        }
        if (obj.has("sounds")) {
            com.google.gson.JsonArray soundsArray = obj.getAsJsonArray("sounds");
            for (com.google.gson.JsonElement el : soundsArray) {
                step.sounds.add(SoundLayer.fromJson(el.getAsJsonObject()));
            }
        }
        if (obj.has("used_hand")) step.usedHand = UsedHand.valueOf(obj.get("used_hand").getAsString().toUpperCase());
        if (obj.has("damage_multiplier")) step.damageMultiplier = obj.get("damage_multiplier").getAsFloat();
        if (obj.has("haste")) step.haste = obj.get("haste").getAsFloat();
        if (obj.has("trailParticle")) step.trailParticle = obj.get("trailParticle").getAsString();
        if (obj.has("impact_sound")) step.impactSound = obj.get("impact_sound").getAsString();
        return step;
    }
}
