package net.dndats.hackersandslashers.datapacks.models;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.datapacks.enums.HitType;

/**
 * Represents a predefined movement/attack that dictates its animation and audio effects.
 * These files are usually located under data/modid/moves.
 *
 * <p><b>JSON Example:</b></p>
 * <pre>
 * {
 *   "animation": "hackersandslashers:hnsattack_one_handed_leftswing",
 *   "sounds": [
 *     {
 *       "sound": "hackersandslashers:base_whoosh",
 *       "pitch": 0.8,
 *       "volume": 1.0
 *     },
 *     {
 *       "sound": "hackersandslashers:medium_swing",
 *       "pitch": 1.0,
 *       "volume": 0.7
 *     }
 *   ]
 * }
 * </pre>
 */
public class MoveDefinition {
    public String animation;
    public String attackSound; // Deprecated, keep for backwards compatibility
    public java.util.List<SoundLayer> sounds = new java.util.ArrayList<>();
    public String impactSound;
    public Float durationSeconds;
    public Float attackWindowStart;
    public Float attackWindowEnd;
    public HitType hitType = HitType.SLASH;
    public boolean isRootMotion = false;
    public WeaponTrailOverride trailParticle;
    public java.util.List<String> trailBones = new java.util.ArrayList<>();
    public WeaponHitboxData visuals;

    public static MoveDefinition fromJson(JsonObject json) {
        MoveDefinition move = new MoveDefinition();
        if (json.has("animation")) move.animation = json.get("animation").getAsString();
        if (json.has("impact_sound")) move.impactSound = json.get("impact_sound").getAsString();
        if (json.has("attack_sound")) {
            move.attackSound = json.get("attack_sound").getAsString();
            move.sounds.add(new SoundLayer(move.attackSound, 1.0f, 1.0f));
        }
        if (json.has("sounds")) {
            com.google.gson.JsonArray soundsArray = json.getAsJsonArray("sounds");
            for (com.google.gson.JsonElement el : soundsArray) {
                move.sounds.add(SoundLayer.fromJson(el.getAsJsonObject()));
            }
        }
        if (json.has("durationSeconds")) move.durationSeconds = json.get("durationSeconds").getAsFloat();
        if (json.has("attack_window_start")) move.attackWindowStart = json.get("attack_window_start").getAsFloat();
        if (json.has("attack_window_end")) move.attackWindowEnd = json.get("attack_window_end").getAsFloat();
        if (json.has("hitType")) {
            move.hitType = HitType.fromString(json.get("hitType").getAsString());
        }
        if (json.has("isRootMotion")) {
            move.isRootMotion = json.get("isRootMotion").getAsBoolean();
        }
        if (json.has("trailParticle")) {
            move.trailParticle = WeaponTrailOverride.fromJson(json.get("trailParticle"));
        }
        
        // Support both old "trailBone" and new "trailBones"
        if (json.has("trailBone")) {
            move.trailBones.add(json.get("trailBone").getAsString());
        }
        if (json.has("trailBones")) {
            com.google.gson.JsonElement bonesElement = json.get("trailBones");
            if (bonesElement.isJsonArray()) {
                for (com.google.gson.JsonElement el : bonesElement.getAsJsonArray()) {
                    move.trailBones.add(el.getAsString());
                }
            } else {
                move.trailBones.add(bonesElement.getAsString());
            }
        }
        
        if (json.has("visuals")) {
            move.visuals = WeaponHitboxData.fromJson(json.getAsJsonObject("visuals"));
        }
        return move;
    }
}