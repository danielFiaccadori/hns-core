package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.utils.helper.EasingHelper;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hnscript.utils.helper.ScriptIdHelper;
import net.minecraft.util.Mth;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Data-driven lifetime animation profile composed of named scalar channels
 * ({@code alpha}, {@code additive}, {@code glow}, {@code scale}), each defined by normalized
 * keyframes ({@code at} in {@code [0.0, 1.0]}) with per-segment easing curves.
 */
@HnsComponent(value = "channels", allowDynamicKeys = true)
@HnsObject(
        value = "animatable_channel",
        directory = "scripts/vfx_channels",
        capability = ScriptEventCapability.NONE,
        syncOrder = 10,
        requireSetupBlock = false,
        requireSetupId = false
)
public class AnimatableChannelProfile extends ScriptableObject {

    public static final String CHANNEL_ALPHA = "alpha";
    public static final String CHANNEL_ADDITIVE = "additive";
    public static final String CHANNEL_GLOW = "glow";
    public static final String CHANNEL_SCALE = "scale";

    public static final AnimatableChannelProfile EMPTY = new AnimatableChannelProfile(null, Collections.emptyMap());

    @HnsProperty("channels")
    private JsonObject channelsBlock = new JsonObject();

    /**
     * Single keyframe inside a normalized lifetime channel track.
     */
    public record Keyframe(float at, float value, String easing) {
        public Keyframe(float at, float value, String easing) {
            this.at = Mth.clamp(at, 0.0f, 1.0f);
            this.value = value;
            this.easing = (easing != null && !easing.isBlank()) ? easing : "linear";
        }

        public JsonObject toJson() {
            JsonObject obj = new JsonObject();
            obj.addProperty("at", this.at);
            obj.addProperty("value", this.value);
            if (!"linear".equalsIgnoreCase(this.easing)) {
                obj.addProperty("easing", this.easing);
            }
            return obj;
        }

        private static Keyframe parseKeyframe(JsonObject obj) {
            float at = obj.has("at") ? obj.get("at").getAsFloat() : 0.0f;
            float value = obj.has("value") ? obj.get("value").getAsFloat() : 1.0f;
            String easing = obj.has("easing") ? obj.get("easing").getAsString() : "linear";
            return new Keyframe(at, value, easing);
        }
    }

    /**
     * Pre-sorted scalar track backed by primitive arrays for allocation-free per-frame/per-vertex sampling.
     */
    public static final class ChannelTrack {
        private List<Keyframe> keyframes;
        private float[] times;
        private float[] values;
        private String[] easings;

        public ChannelTrack() {
            initFromKeyframes(Collections.emptyList());
        }

        public ChannelTrack(List<Keyframe> rawKeyframes) {
            initFromKeyframes(rawKeyframes);
        }

        private void initFromKeyframes(@Nullable List<Keyframe> rawKeyframes) {
            if (rawKeyframes == null || rawKeyframes.isEmpty()) {
                this.keyframes = Collections.emptyList();
                this.times = new float[0];
                this.values = new float[0];
                this.easings = new String[0];
                return;
            }
            List<Keyframe> sorted = new ArrayList<>(rawKeyframes);
            sorted.sort(Comparator.comparingDouble(Keyframe::at));
            this.keyframes = Collections.unmodifiableList(sorted);
            int n = sorted.size();
            this.times = new float[n];
            this.values = new float[n];
            this.easings = new String[n];
            for (int i = 0; i < n; i++) {
                Keyframe kf = sorted.get(i);
                this.times[i] = kf.at();
                this.values[i] = kf.value();
                this.easings[i] = kf.easing();
            }
        }

        /**
         * Samples this track at normalized lifetime progress {@code [0.0, 1.0]}.
         */
        public float sample(float progress, float fallbackValue) {
            int n = this.times.length;
            if (n == 0) {
                return fallbackValue;
            }
            float p = Mth.clamp(progress, 0.0f, 1.0f);
            if (p <= this.times[0]) {
                return this.values[0];
            }
            if (p >= this.times[n - 1]) {
                return this.values[n - 1];
            }
            for (int i = 0; i < n - 1; i++) {
                float t0 = this.times[i];
                float t1 = this.times[i + 1];
                if (p <= t1) {
                    float span = t1 - t0;
                    if (span <= 1e-6f) {
                        return this.values[i + 1];
                    }
                    float localT = (p - t0) / span;
                    float eased = EasingHelper.evaluate(this.easings[i + 1], localT);
                    return this.values[i] + (this.values[i + 1] - this.values[i]) * eased;
                }
            }
            return this.values[n - 1];
        }

        /**
         * @return Maximum value reached across this track's keyframes.
         */
        public float maxValue(float fallbackValue) {
            if (this.values.length == 0) {
                return fallbackValue;
            }
            float max = Float.NEGATIVE_INFINITY;
            for (float v : this.values) {
                if (v > max) {
                    max = v;
                }
            }
            return max;
        }

        public List<Keyframe> getKeyframes() {
            return this.keyframes;
        }

        public JsonObject toJson() {
            JsonObject obj = new JsonObject();
            JsonArray arr = new JsonArray();
            for (Keyframe kf : this.keyframes) {
                arr.add(kf.toJson());
            }
            obj.add("keyframes", arr);
            return obj;
        }

        public static ChannelTrack parseElement(JsonElement el) {
            List<Keyframe> list = new ArrayList<>();
            if (el == null || el.isJsonNull()) {
                return new ChannelTrack(list);
            }
            if (el.isJsonPrimitive()) {
                list.add(new Keyframe(0.0f, el.getAsFloat(), "linear"));
                return new ChannelTrack(list);
            }
            if (el.isJsonArray()) {
                for (JsonElement item : el.getAsJsonArray()) {
                    if (item.isJsonObject()) {
                        list.add(Keyframe.parseKeyframe(item.getAsJsonObject()));
                    }
                }
                return new ChannelTrack(list);
            }
            if (el.isJsonObject()) {
                JsonObject obj = el.getAsJsonObject();
                if (obj.has("keyframes") && obj.get("keyframes").isJsonArray()) {
                    for (JsonElement item : obj.getAsJsonArray("keyframes")) {
                        if (item.isJsonObject()) {
                            list.add(Keyframe.parseKeyframe(item.getAsJsonObject()));
                        }
                    }
                } else if (obj.has("from") || obj.has("to")) {
                    float from = obj.has("from") ? obj.get("from").getAsFloat() : 1.0f;
                    float to = obj.has("to") ? obj.get("to").getAsFloat() : from;
                    String easing = obj.has("easing") ? obj.get("easing").getAsString() : "linear";
                    list.add(new Keyframe(0.0f, from, "linear"));
                    list.add(new Keyframe(1.0f, to, easing));
                } else if (obj.has("value")) {
                    list.add(new Keyframe(0.0f, obj.get("value").getAsFloat(), "linear"));
                }
            }
            return new ChannelTrack(list);
        }
    }

    private Map<String, ChannelTrack> tracks;
    @Nullable
    private ChannelTrack alphaTrack;
    @Nullable
    private ChannelTrack additiveTrack;
    @Nullable
    private ChannelTrack glowTrack;
    @Nullable
    private ChannelTrack scaleTrack;

    public AnimatableChannelProfile() {
        super();
        applyTracks(Collections.emptyMap());
    }

    public AnimatableChannelProfile(@Nullable String id, Map<String, ChannelTrack> tracks) {
        super(id != null && !id.isBlank() ? ScriptIdHelper.resolveScriptId(id) : null);
        applyTracks(tracks);
    }

    private void applyTracks(@Nullable Map<String, ChannelTrack> rawTracks) {
        Map<String, ChannelTrack> safeTracks = new LinkedHashMap<>();
        if (rawTracks != null) {
            for (Map.Entry<String, ChannelTrack> entry : rawTracks.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    safeTracks.put(entry.getKey().toLowerCase(Locale.ROOT), entry.getValue());
                }
            }
        }
        this.tracks = Collections.unmodifiableMap(safeTracks);
        this.alphaTrack = this.tracks.get(CHANNEL_ALPHA);
        this.additiveTrack = this.tracks.get(CHANNEL_ADDITIVE);
        this.glowTrack = this.tracks.get(CHANNEL_GLOW);
        this.scaleTrack = this.tracks.get(CHANNEL_SCALE);
    }

    public Map<String, ChannelTrack> getTracks() {
        return this.tracks;
    }

    public boolean isEmpty() {
        return this.tracks.isEmpty();
    }

    /**
     * Samples the normalized alpha channel at {@code progress} in [0.0, 1.0].
     */
    public float sampleAlpha(float progress) {
        if (this.alphaTrack == null) {
            return 1.0f;
        }
        return Mth.clamp(this.alphaTrack.sample(progress, 1.0f), 0.0f, 1.0f);
    }

    /**
     * Samples the normalized additive blending weight [0.0, 1.0] at {@code progress}.
     */
    public float sampleAdditive(float progress) {
        if (this.additiveTrack == null) {
            return 0.0f;
        }
        return Mth.clamp(this.additiveTrack.sample(progress, 0.0f), 0.0f, 1.0f);
    }

    /**
     * Samples the incandescent core-glow intensity {@code >= 0.0} at {@code progress}.
     */
    public float sampleGlow(float progress) {
        if (this.glowTrack == null) {
            return 0.0f;
        }
        return Math.max(0.0f, this.glowTrack.sample(progress, 0.0f));
    }

    /**
     * Samples the multiplicative lifetime scale factor at {@code progress}.
     */
    public float sampleScale(float progress) {
        if (this.scaleTrack == null) {
            return 1.0f;
        }
        return Math.max(0.0f, this.scaleTrack.sample(progress, 1.0f));
    }

    /**
     * Samples any named channel with a custom fallback.
     */
    public float sampleChannel(String channelName, float progress, float fallbackValue) {
        if (channelName == null) {
            return fallbackValue;
        }
        ChannelTrack track = this.tracks.get(channelName.toLowerCase(Locale.ROOT));
        return track != null ? track.sample(progress, fallbackValue) : fallbackValue;
    }

    /**
     * @return True when either additive or glow channels animate above emissive threshold at any point.
     */
    public boolean hasAnyEmissive() {
        float maxAdd = this.additiveTrack != null ? this.additiveTrack.maxValue(0.0f) : 0.0f;
        float maxGlow = this.glowTrack != null ? this.glowTrack.maxValue(0.0f) : 0.0f;
        return maxAdd > 0.05f || maxGlow > 0.05f;
    }

    /**
     * Serializes the channel map block ({@code { "alpha": { ... }, ... }}).
     */
    public JsonObject toChannelsJson() {
        JsonObject channelsObj = new JsonObject();
        for (Map.Entry<String, ChannelTrack> entry : this.tracks.entrySet()) {
            channelsObj.add(entry.getKey(), entry.getValue().toJson());
        }
        return channelsObj;
    }

    /**
     * Serializes this full profile (top-level {@code id} + {@code channels}).
     */
    public JsonObject toJson() {
        JsonObject root = new JsonObject();
        if (this.id != null) {
            JsonObject setup = new JsonObject();
            setup.addProperty("id", this.id.toString());
            root.add("setup", setup);
        }
        root.add("channels", toChannelsJson());
        return root;
    }

    @HnsPostLoad
    private void bindChannels(@Nullable JsonObject obj) {
        JsonObject source = (this.channelsBlock != null && !this.channelsBlock.entrySet().isEmpty())
                ? this.channelsBlock
                : obj;
        if (source == null || source.entrySet().isEmpty()) {
            return;
        }
        Map<String, ChannelTrack> parsedTracks = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : source.entrySet()) {
            String key = entry.getKey();
            if ("setup".equals(key)) {
                continue;
            }
            ChannelTrack track = ChannelTrack.parseElement(entry.getValue());
            if (!track.getKeyframes().isEmpty()) {
                parsedTracks.put(key.toLowerCase(Locale.ROOT), track);
            }
        }
        applyTracks(parsedTracks);
    }

    /**
     * Returns a new profile combining this base profile with track-level overrides from {@code override}.
     */
    public AnimatableChannelProfile mergeWith(@Nullable AnimatableChannelProfile override) {
        if (override == null || override.isEmpty()) {
            return this;
        }
        if (this.isEmpty()) {
            return override;
        }
        Map<String, ChannelTrack> merged = new LinkedHashMap<>(this.tracks);
        merged.putAll(override.tracks);
        String resolvedId = override.id != null
                ? override.id.toString()
                : (this.id != null ? this.id.toString() : null);
        return new AnimatableChannelProfile(resolvedId, merged);
    }
}

