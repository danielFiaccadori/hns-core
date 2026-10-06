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
    public java.util.Map<String, java.util.List<SoundLayer>> sounds = new java.util.HashMap<>();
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
        if (json.has("impact_sound")) {
            java.util.List<SoundLayer> impactSounds = move.sounds.computeIfAbsent("impact", k -> new java.util.ArrayList<>());
            impactSounds.add(new SoundLayer(json.get("impact_sound").getAsString(), 1.0f, 1.0f));
        }
        if (json.has("attack_sound")) {
            java.util.List<SoundLayer> swingSounds = move.sounds.computeIfAbsent("swing", k -> new java.util.ArrayList<>());
            swingSounds.add(new SoundLayer(json.get("attack_sound").getAsString(), 1.0f, 1.0f));
        }
        if (json.has("sounds")) {
            com.google.gson.JsonElement soundsEl = json.get("sounds");
            if (soundsEl.isJsonArray()) {
                java.util.List<SoundLayer> swingSounds = move.sounds.computeIfAbsent("swing", k -> new java.util.ArrayList<>());
                for (com.google.gson.JsonElement el : soundsEl.getAsJsonArray()) {
                    swingSounds.add(SoundLayer.fromJson(el.getAsJsonObject()));
                }
            } else if (soundsEl.isJsonObject()) {
                JsonObject soundsObj = soundsEl.getAsJsonObject();
                for (String key : soundsObj.keySet()) {
                    java.util.List<SoundLayer> layerList = move.sounds.computeIfAbsent(key, k -> new java.util.ArrayList<>());
                    com.google.gson.JsonArray arr = soundsObj.getAsJsonArray(key);
                    for (com.google.gson.JsonElement el : arr) {
                        layerList.add(SoundLayer.fromJson(el.getAsJsonObject()));
                    }
                }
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