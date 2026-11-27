package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Represents a predefined movement/attack that dictates its animation, audio layers, and trail visuals.
 * Located under {@code data/<namespace>/scripts/moves/} or legacy {@code moves/}.
 */
@HnsObject(
        value = "move",
        aliases = {"move_definition", "moves"},
        directory = "scripts/moves",
        alternateDirectories = {"moves"},
        capability = ScriptEventCapability.COMBAT_AND_VISUAL,
        syncOrder = 50,
        requireSetupBlock = false,
        requireSetupId = false
)
public class MoveDefinition extends CombatScriptableObject {

    @HnsProperty("animation")
    public String animation;

    public Map<String, List<SoundLayer>> sounds = new HashMap<>();

    @HnsProperty("durationSeconds")
    public Float durationSeconds;

    @HnsProperty("attack_window_start")
    public Float attackWindowStart;

    @HnsProperty("attack_window_end")
    public Float attackWindowEnd;

    public HitType hitType = HitType.SLASH;

    @HnsProperty(value = "isRootMotion", aliases = {"rootMotion", "root_motion"})
    public boolean isRootMotion = false;

    @HnsProperty("weaponVfx")
    public WeaponTrailOverride weaponVfx;

    public List<String> trailBones = new ArrayList<>();

    @HnsProperty("visuals")
    public WeaponHitboxData visuals;

    @HnsPostLoad
    private void onLoad(JsonObject json) {
        if (json == null) {
            return;
        }
        SoundLayer.populateSoundLayers(json, this.sounds);

        if (json.has("hitType") && json.get("hitType").isJsonPrimitive()) {
            this.hitType = HitType.fromString(json.get("hitType").getAsString());
        }

        if (json.has("trailBone") && json.get("trailBone").isJsonPrimitive()) {
            this.trailBones.add(json.get("trailBone").getAsString());
        }
        if (json.has("trailBones")) {
            JsonElement bonesElement = json.get("trailBones");
            if (bonesElement.isJsonArray()) {
                for (JsonElement el : bonesElement.getAsJsonArray()) {
                    if (el != null && el.isJsonPrimitive()) {
                        this.trailBones.add(el.getAsString());
                    }
                }
            } else if (bonesElement.isJsonPrimitive()) {
                this.trailBones.add(bonesElement.getAsString());
            }
        }
    }
}
