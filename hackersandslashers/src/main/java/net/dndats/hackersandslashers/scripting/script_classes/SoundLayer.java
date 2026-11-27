package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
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
     * Extracts {@code sounds} arrays/maps as well as shorthand scalar sound keys
     * ({@code attack_sound}, {@code impact_sound}, etc.) into {@code target}.
     */
    public static void populateSoundLayers(JsonObject source, Map<String, List<SoundLayer>> target) {
        if (source == null || target == null) {
            return;
        }
        addScalarSound(source, "attack_sound", "swing", target);
        addScalarSound(source, "impact_sound", "impact", target);
        addScalarSound(source, "chargeSound", "charge", target);
        addScalarSound(source, "releaseSound", "release", target);

        if (!source.has("sounds") || source.get("sounds").isJsonNull()) {
            return;
        }
        JsonElement soundsEl = source.get("sounds");
        HnsComponentSchema<SoundLayer> schema = HnsComponentSchema.of(SoundLayer.class);
        if (soundsEl.isJsonArray()) {
            List<SoundLayer> swingSounds = target.computeIfAbsent("swing", k -> new ArrayList<>());
            for (JsonElement el : soundsEl.getAsJsonArray()) {
                if (el != null && el.isJsonObject()) {
                    swingSounds.add(schema.instantiateAndPopulate(el.getAsJsonObject(), null));
                }
            }
        } else if (soundsEl.isJsonObject()) {
            JsonObject soundsObj = soundsEl.getAsJsonObject();
            for (String key : soundsObj.keySet()) {
                JsonElement layerElem = soundsObj.get(key);
                if (layerElem == null || !layerElem.isJsonArray()) {
                    continue;
                }
                List<SoundLayer> layerList = target.computeIfAbsent(key, k -> new ArrayList<>());
                for (JsonElement el : layerElem.getAsJsonArray()) {
                    if (el != null && el.isJsonObject()) {
                        layerList.add(schema.instantiateAndPopulate(el.getAsJsonObject(), null));
                    }
                }
            }
        }
    }

    private static void addScalarSound(
            JsonObject source,
            String jsonKey,
            String layerKey,
            Map<String, List<SoundLayer>> target
    ) {
        if (source.has(jsonKey) && source.get(jsonKey).isJsonPrimitive()) {
            String soundId = source.get(jsonKey).getAsString();
            if (soundId != null && !soundId.isBlank()) {
                target.computeIfAbsent(layerKey, k -> new ArrayList<>())
                        .add(new SoundLayer(soundId.trim(), 1.0f, 1.0f));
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
