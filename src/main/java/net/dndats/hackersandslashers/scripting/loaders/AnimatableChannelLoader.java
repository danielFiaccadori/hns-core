package net.dndats.hackersandslashers.scripting.loaders;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.script_classes.AnimatableChannelProfile;
import net.dndats.hackersandslashers.scripting.script_classes.AnimatableChannelProfile.ChannelTrack;
import net.dndats.hackersandslashers.scripting.script_classes.AnimatableChannelProfile.Keyframe;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reload listener loading reusable {@link AnimatableChannelProfile} presets from datapacks
 * under {@code data/<namespace>/vfx_channels/*.hns} (or legacy {@code .json}).
 * Also preloads standard built-in presets (e.g. {@code fade_out}, {@code bright_fade_out})
 * so references resolve cleanly both in-game and in unit tests.
 */
public class AnimatableChannelLoader extends HnsScriptReloadListener {

    public static final String DEFAULT_FADE_OUT_ID = HackersAndSlashers.MODID + ":fade_out";
    public static final String DEFAULT_LINEAR_FADE_OUT_ID = HackersAndSlashers.MODID + ":linear_fade_out";
    public static final String DEFAULT_STEADY_ID = HackersAndSlashers.MODID + ":steady";
    public static final String DEFAULT_SHRINK_FADE_OUT_ID = HackersAndSlashers.MODID + ":shrink_fade_out";
    public static final String DEFAULT_BRIGHT_FADE_OUT_ID = HackersAndSlashers.MODID + ":bright_fade_out";

    public static final AnimatableChannelLoader INSTANCE = new AnimatableChannelLoader();

    public final Map<ResourceLocation, AnimatableChannelProfile> profiles = new ConcurrentHashMap<>();

    public AnimatableChannelLoader() {
        super("vfx_channels", "animatable_channel", "animatable_channels", "scripts/vfx_channels", "scripting/vfx_channels");
        preloadBuiltins(this.profiles);
    }

    /**
     * Resolves a channel profile by string ID (auto-prefixing {@code hackersandslashers:} when unqualified).
     */
    @Nullable
    public static AnimatableChannelProfile get(@Nullable String idString) {
        if (idString == null || idString.isBlank()) {
            return null;
        }
        String clean = idString.trim();
        ResourceLocation loc = clean.contains(":")
                ? ResourceLocation.tryParse(clean)
                : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, clean);
        if (loc == null) {
            return null;
        }
        return INSTANCE.profiles.get(loc);
    }

    /**
     * Resolves a channel profile by resource location.
     */
    @Nullable
    public static AnimatableChannelProfile get(@Nullable ResourceLocation id) {
        return id != null ? INSTANCE.profiles.get(id) : null;
    }

    /**
     * Preloads standard built-in fallback presets into the target registry map.
     */
    public static void preloadBuiltins(Map<ResourceLocation, AnimatableChannelProfile> target) {
        registerBuiltin(target, DEFAULT_FADE_OUT_ID, Map.of(
                AnimatableChannelProfile.CHANNEL_ALPHA, fadeCurve(1.0f, 0.0f, "EASE_OUT_QUAD")
        ));
        registerBuiltin(target, DEFAULT_LINEAR_FADE_OUT_ID, Map.of(
                AnimatableChannelProfile.CHANNEL_ALPHA, fadeCurve(1.0f, 0.0f, "LINEAR")
        ));
        registerBuiltin(target, HackersAndSlashers.MODID + ":fade_in_out", Map.of(
                AnimatableChannelProfile.CHANNEL_ALPHA, new ChannelTrack(List.of(
                        new Keyframe(0.0f, 0.0f, "linear"),
                        new Keyframe(0.5f, 1.0f, "EASE_IN_OUT_SINE"),
                        new Keyframe(1.0f, 0.0f, "EASE_IN_OUT_SINE")
                ))
        ));
        registerBuiltin(target, HackersAndSlashers.MODID + ":additive_fade_out", Map.of(
                AnimatableChannelProfile.CHANNEL_ALPHA, fadeCurve(1.0f, 0.0f, "EASE_OUT_QUAD"),
                AnimatableChannelProfile.CHANNEL_ADDITIVE, constantTrack(1.0f)
        ));
        registerBuiltin(target, HackersAndSlashers.MODID + ":additive_linear_fade_out", Map.of(
                AnimatableChannelProfile.CHANNEL_ALPHA, fadeCurve(1.0f, 0.0f, "LINEAR"),
                AnimatableChannelProfile.CHANNEL_ADDITIVE, constantTrack(1.0f)
        ));
        registerBuiltin(target, HackersAndSlashers.MODID + ":additive_steady", Map.of(
                AnimatableChannelProfile.CHANNEL_ALPHA, constantTrack(1.0f),
                AnimatableChannelProfile.CHANNEL_ADDITIVE, constantTrack(1.0f)
        ));
        registerBuiltin(target, HackersAndSlashers.MODID + ":additive_grow_fade", Map.of(
                AnimatableChannelProfile.CHANNEL_ALPHA, fadeCurve(1.0f, 0.0f, "EASE_OUT_QUAD"),
                AnimatableChannelProfile.CHANNEL_ADDITIVE, constantTrack(1.0f),
                AnimatableChannelProfile.CHANNEL_SCALE, fadeCurve(0.5f, 2.0f, "LINEAR")
        ));
        registerBuiltin(target, HackersAndSlashers.MODID + ":core_glow_fade_out", Map.of(
                AnimatableChannelProfile.CHANNEL_ALPHA, fadeCurve(1.0f, 0.0f, "EASE_OUT_QUAD"),
                AnimatableChannelProfile.CHANNEL_ADDITIVE, constantTrack(1.0f),
                AnimatableChannelProfile.CHANNEL_GLOW, constantTrack(1.0f)
        ));
        registerBuiltin(target, DEFAULT_SHRINK_FADE_OUT_ID, Map.of(
                AnimatableChannelProfile.CHANNEL_ALPHA, fadeCurve(1.0f, 0.0f, "EASE_OUT_QUAD"),
                AnimatableChannelProfile.CHANNEL_SCALE, fadeCurve(1.0f, 0.5f, "LINEAR")
        ));
        registerBuiltin(target, DEFAULT_STEADY_ID, Map.of(
                AnimatableChannelProfile.CHANNEL_ALPHA, constantTrack(1.0f)
        ));
        registerBuiltin(target, DEFAULT_BRIGHT_FADE_OUT_ID, Map.of(
                AnimatableChannelProfile.CHANNEL_ALPHA, new ChannelTrack(List.of(
                        new Keyframe(0.0f, 1.0f, "linear"),
                        new Keyframe(1.0f, 0.0f, "EASE_OUT_QUAD")
                )),
                AnimatableChannelProfile.CHANNEL_ADDITIVE, new ChannelTrack(List.of(
                        new Keyframe(0.0f, 1.0f, "linear"),
                        new Keyframe(0.7f, 0.25f, "EASE_OUT_QUAD"),
                        new Keyframe(1.0f, 0.0f, "LINEAR")
                )),
                AnimatableChannelProfile.CHANNEL_GLOW, new ChannelTrack(List.of(
                        new Keyframe(0.0f, 1.0f, "linear"),
                        new Keyframe(0.6f, 0.0f, "EASE_OUT_CUBIC")
                ))
        ));
    }

    private static ChannelTrack fadeCurve(float from, float to, String easing) {
        return new ChannelTrack(List.of(
                new Keyframe(0.0f, from, "linear"),
                new Keyframe(1.0f, to, easing)
        ));
    }

    private static ChannelTrack constantTrack(float value) {
        return new ChannelTrack(List.of(new Keyframe(0.0f, value, "linear")));
    }

    private static void registerBuiltin(Map<ResourceLocation, AnimatableChannelProfile> target, String id, Map<String, ChannelTrack> tracks) {
        ResourceLocation loc = ResourceLocation.parse(id);
        target.put(loc, new AnimatableChannelProfile(id, new LinkedHashMap<>(tracks)));
    }

    /**
     * Parses and resolves the canonical identifier of a loaded channel script entry.
     */
    public static ResourceLocation resolveProfileId(ResourceLocation fileId, JsonObject rootObj) {
        String rawId = null;
        if (rootObj.has("id") && rootObj.get("id").isJsonPrimitive()) {
            rawId = rootObj.get("id").getAsString();
        } else if (rootObj.has("setup") && rootObj.get("setup").isJsonObject()) {
            JsonObject setup = rootObj.getAsJsonObject("setup");
            if (setup.has("id") && setup.get("id").isJsonPrimitive()) {
                rawId = setup.get("id").getAsString();
            }
        }
        if (rawId != null && !rawId.isBlank()) {
            ResourceLocation parsed = rawId.contains(":")
                    ? ResourceLocation.tryParse(rawId.trim())
                    : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, rawId.trim());
            if (parsed != null) {
                return parsed;
            }
        }
        return fileId;
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> map,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        Map<ResourceLocation, AnimatableChannelProfile> loaded = new HashMap<>();
        preloadBuiltins(loaded);

        map.forEach((id, json) -> {
            try {
                if (json.isJsonObject()) {
                    JsonObject obj = json.getAsJsonObject();
                    ResourceLocation profileId = resolveProfileId(id, obj);
                    AnimatableChannelProfile parsed = AnimatableChannelProfile.fromJson(obj);
                    AnimatableChannelProfile withId = parsed.getId() != null
                            ? parsed
                            : new AnimatableChannelProfile(profileId.toString(), parsed.getTracks());
                    loaded.put(profileId, withId);
                }
            } catch (Exception e) {
                FancyLogger.recordDatapackError("VFX_CHANNEL_PARSE", id.toString(),
                        "AnimatableChannel parsing error: " + e.getMessage(),
                        "Check vfx_channels script syntax and keyframe fields.");
            }
        });

        replaceMapContents(profiles, loaded);
        HackersAndSlashers.LOGGER.info("Loaded {} animatable VFX channel profiles", profiles.size());
    }
}

