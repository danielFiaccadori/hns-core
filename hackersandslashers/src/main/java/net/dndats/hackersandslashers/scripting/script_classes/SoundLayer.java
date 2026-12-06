package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.utils.helper.HnsParserHelper;
import net.dndats.hnscript.utils.helper.HnsSoundHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure audio layer descriptor carrying a sound or {@link SoundEffectDefinition} identifier,
 * relative pitch/volume, and optional {@code param var} overrides for parameterized {@code sound_effect} calls.
 */
@HnsComponent(allowDynamicKeys = true)
public class SoundLayer {

    private static final Set<String> LITERAL_LAYER_KEYS = Set.of("sound", "pitch", "volume");
    private static final Set<String> PARAMETERIZED_RESERVED_KEYS = Set.of("id", "sound", "pitch", "volume");

    @HnsProperty("id")
    @Nullable
    public String id;
    @HnsProperty("sound")
    public String sound;
    @HnsProperty("pitch")
    public float pitch = 1.0f;
    @HnsProperty("volume")
    public float volume = 1.0f;

    public transient String rawSound;
    public Map<String, Object> paramOverrides = new LinkedHashMap<>();

    public SoundLayer() {
    }

    public SoundLayer(String sound, float pitch, float volume) {
        this.sound = sound;
        this.pitch = pitch;
        this.volume = volume;
    }

    public SoundLayer(String sound, float pitch, float volume, @Nullable Map<String, Object> paramOverrides) {
        this.sound = sound;
        this.pitch = pitch;
        this.volume = volume;
        if (paramOverrides != null && !paramOverrides.isEmpty()) {
            this.paramOverrides.putAll(paramOverrides);
        }
    }

    @HnsPostLoad
    private void resolveSoundReference(@Nullable JsonElement raw) {
        if (raw == null || raw.isJsonNull()) {
            return;
        }
        if (raw.isJsonPrimitive() && raw.getAsJsonPrimitive().isString()) {
            this.rawSound = raw.getAsString();
            this.sound = this.rawSound.isBlank() ? this.rawSound : HnsSoundHelper.resolveSoundString(this.rawSound);
            return;
        }
        if (!raw.isJsonObject()) {
            return;
        }
        JsonObject obj = raw.getAsJsonObject();
        if (obj.has("id") && !obj.get("id").isJsonNull()) {
            if (this.id == null || this.id.isBlank()) {
                throw new IllegalArgumentException("Sound effect reference 'id' cannot be blank.");
            }
            this.rawSound = this.id.trim();
            this.sound = this.rawSound;
            for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                String key = entry.getKey();
                if (!PARAMETERIZED_RESERVED_KEYS.contains(key) && entry.getValue() != null && !entry.getValue().isJsonNull()) {
                    Object converted = HnsParserHelper.jsonElementToJavaObject(entry.getValue());
                    this.paramOverrides.put(key, resolveOverrideValue(converted));
                }
            }
            return;
        }

        for (String key : obj.keySet()) {
            if (!LITERAL_LAYER_KEYS.contains(key)) {
                throw new IllegalArgumentException("Unknown property '" + key + "' in sound layer.");
            }
        }
        if (this.sound != null) {
            this.rawSound = this.sound;
            if (!this.sound.isBlank()) {
                this.sound = HnsSoundHelper.resolveSoundString(this.sound);
            }
        }
    }

    private static Object resolveOverrideValue(@Nullable Object value) {
        if (value instanceof String str) {
            return str.isBlank() ? "" : HnsSoundHelper.resolveSoundString(str);
        }
        if (value instanceof List<?> list) {
            List<Object> resolvedList = new ArrayList<>(list.size());
            for (Object item : list) {
                resolvedList.add(item instanceof String s && !s.isBlank()
                        ? HnsSoundHelper.resolveSoundString(s)
                        : item);
            }
            return resolvedList;
        }
        return value;
    }

    /**
     * Parses a single {@link SoundLayer} from either a scalar sound string or a structured JSON object,
     * resolving relative {@code .ogg} paths and inline Base64 payloads via {@link HnsSoundHelper}.
     *
     * @param elem   Source JSON element (primitive string or object).
     * @param schema Optional cached {@link HnsComponentSchema} for {@link SoundLayer}.
     * @return Populated {@link SoundLayer}, or {@code null} if the element lacks a valid sound identifier.
     */
    @Nullable
    public static SoundLayer fromJsonElement(
            @Nullable JsonElement elem,
            @Nullable HnsComponentSchema<SoundLayer> schema
    ) {
        if (elem == null || elem.isJsonNull()) {
            return null;
        }
        if (elem.isJsonPrimitive() && elem.getAsJsonPrimitive().isString()) {
            String raw = elem.getAsString();
            String resolved = HnsSoundHelper.resolveSoundString(raw);
            if (resolved != null && !resolved.isBlank()) {
                SoundLayer layer = new SoundLayer(resolved.trim(), 1.0f, 1.0f);
                layer.rawSound = raw;
                return layer;
            }
            return null;
        }
        if (elem.isJsonObject()) {
            HnsComponentSchema<SoundLayer> effectiveSchema = schema != null ? schema : HnsComponentSchema.of(SoundLayer.class);
            SoundLayer layer = effectiveSchema.instantiateAndPopulate(elem.getAsJsonObject(), null);
            if (layer.sound != null && !layer.sound.isBlank()) {
                return layer;
            }
        }
        return null;
    }

    /**
     * Parses {@code elem} into one or more {@link SoundLayer} entries and appends them to {@code targetList}.
     */
    public static void appendLayersFromElement(
            @Nullable JsonElement elem,
            @Nullable HnsComponentSchema<SoundLayer> schema,
            List<SoundLayer> targetList
    ) {
        if (elem == null || elem.isJsonNull() || targetList == null) {
            return;
        }
        HnsComponentSchema<SoundLayer> effectiveSchema = schema != null ? schema : HnsComponentSchema.of(SoundLayer.class);
        if (elem.isJsonArray()) {
            for (JsonElement entry : elem.getAsJsonArray()) {
                SoundLayer parsed = fromJsonElement(entry, effectiveSchema);
                if (parsed != null) {
                    targetList.add(parsed);
                }
            }
            return;
        }
        SoundLayer parsed = fromJsonElement(elem, effectiveSchema);
        if (parsed != null) {
            targetList.add(parsed);
        }
    }

    public JsonObject toJson() {
        JsonObject obj = new JsonObject();
        if (!this.paramOverrides.isEmpty() && this.sound != null) {
            obj.addProperty("id", this.sound);
            for (Map.Entry<String, Object> entry : this.paramOverrides.entrySet()) {
                obj.add(entry.getKey(), HnsParserHelper.javaObjectToJsonElement(entry.getValue()));
            }
        } else if (this.sound != null) {
            obj.addProperty("sound", this.sound);
        }
        obj.addProperty("pitch", this.pitch);
        obj.addProperty("volume", this.volume);
        return obj;
    }

    public void write(RegistryFriendlyByteBuf buf) {
        buf.writeUtf(this.sound != null ? this.sound : "");
        buf.writeFloat(this.pitch);
        buf.writeFloat(this.volume);
        buf.writeVarInt(this.paramOverrides.size());
        for (Map.Entry<String, Object> entry : this.paramOverrides.entrySet()) {
            buf.writeUtf(entry.getKey());
            buf.writeUtf(entry.getValue() != null ? HnsParserHelper.javaObjectToJsonElement(entry.getValue()).toString() : "null");
        }
    }

    public static SoundLayer read(RegistryFriendlyByteBuf buf) {
        String sound = buf.readUtf();
        if (sound.isEmpty()) sound = null;
        float pitch = buf.readFloat();
        float volume = buf.readFloat();
        SoundLayer layer = new SoundLayer(sound, pitch, volume);
        int overrideCount = buf.readVarInt();
        for (int i = 0; i < overrideCount; i++) {
            String key = buf.readUtf();
            String rawJson = buf.readUtf();
            JsonElement parsed = JsonParser.parseString(rawJson);
            layer.paramOverrides.put(key, HnsParserHelper.jsonElementToJavaObject(parsed));
        }
        return layer;
    }
}
