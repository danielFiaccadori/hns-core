package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.utils.helper.CombatSoundHelper;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.loaders.AnnotatedScriptObjectLoader;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.registry.HnsObjectRegistry;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hnscript.utils.helper.HnsSoundHelper;
import net.dndats.hnscript.utils.helper.ScriptIdHelper;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reusable layered sound effect definition ({@code sound_effect}) loaded from datapacks.
 * Mirrors visual effect definitions by encapsulating one or more {@link SoundLayer} entries,
 * global volume/pitch multipliers, {@code param var} overrides, and client-safe lifecycle events.
 */
@HnsObject(
        value = "sound_effect",
        directory = "scripts/sound_effect",
        capability = ScriptEventCapability.CLIENT_SIDE,
        syncOrder = 70,
        requireSetupBlock = true,
        requireSetupId = false
)
public class SoundEffectDefinition extends ScriptableObject {

    protected final Map<String, Object> declaredParameters = new LinkedHashMap<>();
    @HnsProperty(value = "layers", scope = PropertyScope.SETUP_ONLY)
    private List<SoundLayer> soundLayers = new ArrayList<>();
    @HnsProperty(value = "volume", scope = PropertyScope.SETUP_ONLY)
    private float volume = 1.0f;
    @HnsProperty(value = "pitch", scope = PropertyScope.SETUP_ONLY)
    private float pitch = 1.0f;
    private JsonObject payloadJson = new JsonObject();

    public SoundEffectDefinition() {
        super();
    }

    public SoundEffectDefinition(List<SoundLayer> soundLayers) {
        super();
        this.soundLayers = soundLayers != null ? List.copyOf(soundLayers) : List.of();
    }

    public SoundEffectDefinition(ResourceLocation id, List<SoundLayer> soundLayers) {
        super(id);
        this.soundLayers = soundLayers != null ? List.copyOf(soundLayers) : List.of();
    }

    public List<SoundLayer> getLayers() {
        return this.soundLayers;
    }

    public List<SoundLayer> getSoundLayers() {
        return this.soundLayers;
    }

    public float getVolume() {
        return this.volume;
    }

    public float getPitch() {
        return this.pitch;
    }

    /**
     * Returns declared {@code param var} parameter defaults configured in this sound effect's {@code setup} block.
     */
    public Map<String, Object> getDeclaredParameters() {
        return Collections.unmodifiableMap(this.declaredParameters);
    }

    @Override
    public void populateFromParsedScript(ParsedHnsScript script) {
        super.populateFromParsedScript(script);
        if (script != null && script.abilityParameters() != null) {
            for (Map.Entry<String, Object> entry : script.abilityParameters().entrySet()) {
                Object val = entry.getValue();
                if (val instanceof String str && !str.isBlank()
                        && CombatSoundHelper.isCombatSoundParameterKey(entry.getKey())) {
                    val = HnsSoundHelper.resolveSoundString(str);
                }
                this.declaredParameters.put(entry.getKey(), val);
            }
        }
        if (this.soundLayers != null && !this.declaredParameters.isEmpty()) {
            for (SoundLayer layer : this.soundLayers) {
                if (layer != null && layer.rawSound != null && this.declaredParameters.containsKey(layer.rawSound)) {
                    layer.sound = layer.rawSound;
                }
            }
        }
    }

    @Override
    public ScriptEventCapability getEventCapability() {
        return ScriptEventCapability.CLIENT_SIDE;
    }

    public JsonObject toPayloadJson() {
        return this.payloadJson.deepCopy();
    }

    /**
     * Resolves a registered {@link SoundEffectDefinition} by resource identifier or short script name.
     *
     * @param rawId Qualified ({@code namespace:id}) or short sound effect identifier.
     * @return Matching {@link SoundEffectDefinition}, or {@code null} if none is registered.
     */
    @Nullable
    public static SoundEffectDefinition resolve(@Nullable String rawId) {
        if (rawId == null || rawId.isBlank()) {
            return null;
        }
        AnnotatedScriptObjectLoader<SoundEffectDefinition> loader = HnsObjectRegistry.getLoader(SoundEffectDefinition.class);
        if (loader == null) {
            return null;
        }
        ResourceLocation direct = ResourceLocation.tryParse(rawId.trim());
        if (direct != null) {
            SoundEffectDefinition found = loader.get(direct);
            if (found != null) {
                return found;
            }
        }
        ResourceLocation resolved = ScriptIdHelper.resolveScriptId(rawId);
        return resolved != null ? loader.get(resolved) : null;
    }

    @HnsPostLoad
    private void buildAndValidate(JsonObject root) {
        List<SoundLayer> validLayers = new ArrayList<>();
        if (this.soundLayers != null) {
            for (SoundLayer layer : this.soundLayers) {
                if (layer != null && layer.sound != null && !layer.sound.isBlank()) {
                    validLayers.add(layer);
                }
            }
        }
        if (validLayers.isEmpty()) {
            throw new IllegalArgumentException(
                    "Missing required non-empty setup property 'layers' in sound_effect."
            );
        }

        this.soundLayers = List.copyOf(validLayers);
        this.payloadJson = buildPayload();
    }

    private JsonObject buildPayload() {
        JsonObject payload = new JsonObject();
        JsonArray layersArr = new JsonArray();
        for (SoundLayer layer : this.soundLayers) {
            layersArr.add(layer.toJson());
        }
        payload.add("layers", layersArr);
        payload.addProperty("volume", this.volume);
        payload.addProperty("pitch", this.pitch);
        return payload;
    }
}
