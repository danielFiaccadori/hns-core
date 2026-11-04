package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonObject;
import net.minecraft.network.RegistryFriendlyByteBuf;

/**
 * Represents a single sound layer inside a "sounds" array in JSON.
 * It contains the sound event ID, its relative pitch, and its volume.
 *
 * <p><b>JSON Example:</b></p>
 * <pre>
 * {
 *   "sound": "hackersandslashers:base_whoosh",
 *   "pitch": 0.8,
 *   "volume": 1.0
 * }
 * </pre>
 */
public class SoundLayer {
    public String sound;
    public float pitch = 1.0f;
    public float volume = 1.0f;

    public SoundLayer(String sound, float pitch, float volume) {
        this.sound = sound;
        this.pitch = pitch;
        this.volume = volume;
    }

    public static SoundLayer fromJson(JsonObject json) {
        String sound = json.has("sound") ? json.get("sound").getAsString() : null;
        float pitch = json.has("pitch") ? json.get("pitch").getAsFloat() : 1.0f;
        float volume = json.has("volume") ? json.get("volume").getAsFloat() : 1.0f;
        return new SoundLayer(sound, pitch, volume);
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
