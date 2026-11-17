package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
    public Map<String, List<SoundLayer>> sounds = new HashMap<>();
    public Float durationSeconds;
    public Float attackWindowStart;
    public Float attackWindowEnd;
    public HitType hitType = HitType.SLASH;
    public boolean isRootMotion = false;
    public boolean rootMotionFollowCamera = false;
    public WeaponTrailOverride trailParticle;
    public List<String> trailBones = new ArrayList<>();
    public WeaponHitboxData visuals;

    public static MoveDefinition fromJson(JsonObject json) {
        MoveDefinition move = new MoveDefinition();
        if (json.has("animation")) move.animation = json.get("animation").getAsString();
        if (json.has("impact_sound")) {
            List<SoundLayer> impactSounds = move.sounds.computeIfAbsent("impact", k -> new ArrayList<>());
            impactSounds.add(new SoundLayer(json.get("impact_sound").getAsString(), 1.0f, 1.0f));
        }
        if (json.has("attack_sound")) {
            List<SoundLayer> swingSounds = move.sounds.computeIfAbsent("swing", k -> new ArrayList<>());
            swingSounds.add(new SoundLayer(json.get("attack_sound").getAsString(), 1.0f, 1.0f));
        }
        if (json.has("sounds")) {
            JsonElement soundsEl = json.get("sounds");
            if (soundsEl.isJsonArray()) {
                List<SoundLayer> swingSounds = move.sounds.computeIfAbsent("swing", k -> new ArrayList<>());
                for (JsonElement el : soundsEl.getAsJsonArray()) {
                    swingSounds.add(SoundLayer.fromJson(el.getAsJsonObject()));
                }
            } else if (soundsEl.isJsonObject()) {
                JsonObject soundsObj = soundsEl.getAsJsonObject();
                for (String key : soundsObj.keySet()) {
                    List<SoundLayer> layerList = move.sounds.computeIfAbsent(key, k -> new ArrayList<>());
                    JsonArray arr = soundsObj.getAsJsonArray(key);
                    for (JsonElement el : arr) {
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
        } else if (json.has("rootMotion")) {
            move.isRootMotion = json.get("rootMotion").getAsBoolean();
        } else if (json.has("root_motion")) {
            move.isRootMotion = json.get("root_motion").getAsBoolean();
        }
        if (json.has("rootMotionFollowCamera")) {
            move.rootMotionFollowCamera = json.get("rootMotionFollowCamera").getAsBoolean();
        } else if (json.has("root_motion_follow_camera")) {
            move.rootMotionFollowCamera = json.get("root_motion_follow_camera").getAsBoolean();
        }
        if (json.has("trailParticle")) {
            move.trailParticle = WeaponTrailOverride.fromJson(json.get("trailParticle"));
        }
        
        // Support both old "trailBone" and new "trailBones"
        if (json.has("trailBone")) {
            move.trailBones.add(json.get("trailBone").getAsString());
        }
        if (json.has("trailBones")) {
            JsonElement bonesElement = json.get("trailBones");
            if (bonesElement.isJsonArray()) {
                for (JsonElement el : bonesElement.getAsJsonArray()) {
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