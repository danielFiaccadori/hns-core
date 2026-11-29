package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.utils.helper.HnsSoundHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Represents a single sound layer inside a {@code sounds} block or array.
 * Holds the sound event identifier, relative pitch, and playback volume.
 */
public class SoundLayer {

    @HnsProperty("sound")
    public String sound;
    @HnsProperty("pitch")
    public float pitch = 1.0f;
    @HnsProperty("volume")
    public float volume = 1.0f;

    public SoundLayer() {
    }

    public SoundLayer(String sound, float pitch, float volume) {
        this.sound = sound;
        this.pitch = pitch;
        this.volume = volume;
    }

    /**
     * Extracts {@code sounds} blocks, arrays, scalar strings, and shorthand keys
     * ({@code attack_sound}, {@code swingSound}, {@code impact_sound}, etc.) into {@code target},
     * resolving each entry through the unified {@link HnsSoundHelper} channel.
     */
    public static void populateSoundLayers(JsonObject source, Map<String, List<SoundLayer>> target) {
        if (source == null || target == null) {
            return;
        }
        addScalarSound(source, "attack_sound", "swing", target);
        addScalarSound(source, "swingSound", "swing", target);
        addScalarSound(source, "swing_sound", "swing", target);
        addScalarSound(source, "impact_sound", "impact", target);
        addScalarSound(source, "impactSound", "impact", target);
        addScalarSound(source, "chargeSound", "charge", target);
        addScalarSound(source, "charge_sound", "charge", target);
        addScalarSound(source, "releaseSound", "release", target);
        addScalarSound(source, "release_sound", "release", target);

        if (!source.has("sounds") || source.get("sounds").isJsonNull()) {
            return;
        }
        JsonElement soundsEl = source.get("sounds");
        HnsComponentSchema<SoundLayer> schema = HnsComponentSchema.of(SoundLayer.class);
        if (soundsEl.isJsonArray()) {
            List<SoundLayer> swingSounds = target.computeIfAbsent("swing", k -> new ArrayList<>());
            for (JsonElement el : soundsEl.getAsJsonArray()) {
                addLayerElement(el, schema, swingSounds);
            }
        } else if (soundsEl.isJsonPrimitive() && soundsEl.getAsJsonPrimitive().isString()) {
            addLayerElement(soundsEl, schema, target.computeIfAbsent("swing", k -> new ArrayList<>()));
        } else if (soundsEl.isJsonObject()) {
            JsonObject soundsObj = soundsEl.getAsJsonObject();
            if (soundsObj.has("sound")) {
                addLayerElement(soundsObj, schema, target.computeIfAbsent("swing", k -> new ArrayList<>()));
                return;
            }
            for (String key : soundsObj.keySet()) {
                JsonElement layerElem = soundsObj.get(key);
                if (layerElem == null || layerElem.isJsonNull()) {
                    continue;
                }
                List<SoundLayer> layerList = target.computeIfAbsent(key, k -> new ArrayList<>());
                if (layerElem.isJsonArray()) {
                    for (JsonElement el : layerElem.getAsJsonArray()) {
                        addLayerElement(el, schema, layerList);
                    }
                } else {
                    addLayerElement(layerElem, schema, layerList);
                }
            }
        }
    }

    private static void addLayerElement(
            JsonElement elem,
            HnsComponentSchema<SoundLayer> schema,
            List<SoundLayer> targetList
    ) {
        if (elem == null || elem.isJsonNull()) {
            return;
        }
        if (elem.isJsonPrimitive() && elem.getAsJsonPrimitive().isString()) {
            String resolved = HnsSoundHelper.resolveSoundString(elem.getAsString());
            if (resolved != null && !resolved.isBlank()) {
                targetList.add(new SoundLayer(resolved, 1.0f, 1.0f));
            }
            return;
        }
        if (elem.isJsonObject()) {
            SoundLayer layer = schema.instantiateAndPopulate(elem.getAsJsonObject(), null);
            if (layer.sound != null && !layer.sound.isBlank()) {
                layer.sound = HnsSoundHelper.resolveSoundString(layer.sound);
                targetList.add(layer);
            }
        }
    }

    private static void addScalarSound(
            JsonObject source,
            String jsonKey,
            String layerKey,
            Map<String, List<SoundLayer>> target
    ) {
        if (source.has(jsonKey) && source.get(jsonKey).isJsonPrimitive() && source.get(jsonKey).getAsJsonPrimitive().isString()) {
            String rawSound = source.get(jsonKey).getAsString();
            String resolved = HnsSoundHelper.resolveSoundString(rawSound);
            if (resolved != null && !resolved.isBlank()) {
                target.computeIfAbsent(layerKey, k -> new ArrayList<>())
                        .add(new SoundLayer(resolved.trim(), 1.0f, 1.0f));
            }
        }
    }

    public void write(RegistryFriendlyByteBuf buf) {
        buf.writeUtf(this.sound != null ? this.sound : "");
        buf.writeFloat(this.pitch);
        buf.writeFloat(this.volume);
    }

    public static SoundLayer read(RegistryFriendlyByteBuf buf) {
        String sound = buf.readUtf();
        if (sound.isEmpty()) sound = null;
        float pitch = buf.readFloat();
        float volume = buf.readFloat();
        return new SoundLayer(sound, pitch, volume);
    }
}
