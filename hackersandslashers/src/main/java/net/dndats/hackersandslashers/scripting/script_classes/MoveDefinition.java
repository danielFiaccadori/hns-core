package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.utils.helper.CombatSoundHelper;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Represents a predefined movement/attack that dictates its animation, audio layers, and trail visuals.
 * Located under {@code data/<namespace>/scripts/moves/}.
 */
@HnsObject(
        value = "move",
        directory = "scripts/moves",
        capability = ScriptEventCapability.BIDIRECTIONAL,
        syncOrder = 50,
        requireSetupBlock = false,
        requireSetupId = false
)
public class MoveDefinition extends CombatScriptableObject {

    @HnsProperty("animation")
    public String animation;

    public Map<String, List<SoundLayer>> sounds = new HashMap<>();

    @Nullable
    @HnsProperty("sounds")
    private transient JsonElement soundsElement = null;

    @Nullable
    @HnsProperty("swingSound")
    private transient JsonElement swingSound = null;

    @Nullable
    @HnsProperty("impactSound")
    private transient JsonElement impactSound = null;

    @Nullable
    @HnsProperty("chargeSound")
    private transient JsonElement chargeSound = null;

    @Nullable
    @HnsProperty("releaseSound")
    private transient JsonElement releaseSound = null;

    @HnsProperty("durationSeconds")
    public Float durationSeconds;

    @HnsProperty("attackWindowStart")
    public Float attackWindowStart;

    @HnsProperty("attackWindowEnd")
    public Float attackWindowEnd;

    @HnsProperty("hitType")
    public HitType hitType = HitType.SLASH;

    @HnsProperty("isRootMotion")
    public boolean isRootMotion = false;

    @HnsProperty("weaponVfx")
    public WeaponTrailOverride weaponVfx;

    @HnsProperty("trailBones")
    public List<String> trailBones = new ArrayList<>();

    @HnsProperty("visuals")
    public WeaponHitboxData visuals;

    @HnsPostLoad
    private void onLoad(JsonObject json) {
        if (json == null) {
            return;
        }
        CombatSoundHelper.populateCombatSoundLayers(json, this.sounds);
        if (this.hitType == null) {
            this.hitType = HitType.SLASH;
        }
        if (this.trailBones == null) {
            this.trailBones = new ArrayList<>();
        }
    }
}
