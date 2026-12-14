package net.dndats.hackersandslashers.utils.helper;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.SoundEffectDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.SoundLayer;
import net.dndats.hnscript.api.HnsActionContext;
import net.dndats.hnscript.scripting.ast.ActionParams;
import net.dndats.hnscript.scripting.execution.HnsSoundManager;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.utils.helper.HnsSoundHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Utility helper responsible for extracting combat-phase sound mappings ({@code swing}, {@code impact},
 * {@code charge}, {@code release}) and expanding/playing layered {@link SoundEffectDefinition} assets.
 */
public class CombatSoundHelper {

    private static final int MAX_SOUND_EFFECT_DEPTH = 4;

    private static final Set<String> COMBAT_SOUND_PARAM_KEYS = Set.of(
            "weaponSounds"
    );

    /**
     * Checks whether a parameter key represents a combat sound reference in HnS scripts/abilities.
     */
    public static boolean isCombatSoundParameterKey(@Nullable String key) {
        return key != null && COMBAT_SOUND_PARAM_KEYS.contains(key);
    }

    /**
     * Registers all Hackers 'n Slashers combat sound parameter keys with {@link HnsSoundHelper}.
     */
    public static void registerSoundParameterKeys() {
        HnsSoundHelper.registerSoundParameterKeys(COMBAT_SOUND_PARAM_KEYS.toArray(new String[0]));
    }

    /**
     * Recursively resolves relative {@code .ogg} paths and inline Base64 audio payloads inside
     * combat sound parameter values (such as {@code weaponSounds { swing = [...], impact = [...] }}).
     */
    @Nullable
    public static Object resolveCombatSoundParameterValue(@Nullable String key, @Nullable Object value) {
        if (!isCombatSoundParameterKey(key) || value == null) {
            return value;
        }
        return resolveSoundParamEntry(value, false);
    }

    private static Object resolveSoundParamEntry(Object value, boolean insideLayerObject) {
        if (value instanceof String str) {
            return str.isBlank() ? str : HnsSoundHelper.resolveSoundString(str);
        }
        if (value instanceof List<?> list) {
            List<Object> resolvedList = new ArrayList<>(list.size());
            for (Object item : list) {
                resolvedList.add(item != null ? resolveSoundParamEntry(item, false) : null);
            }
            return resolvedList;
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> resolvedMap = new LinkedHashMap<>(map.size());
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (!(entry.getKey() instanceof String subKey)) {
                    continue;
                }
                Object subVal = entry.getValue();
                if (subVal == null) {
                    continue;
                }
                if ("pitch".equals(subKey) || "volume".equals(subKey)) {
                    resolvedMap.put(subKey, subVal);
                } else if (!insideLayerObject || "sound".equals(subKey)) {
                    resolvedMap.put(subKey, resolveSoundParamEntry(subVal, !insideLayerObject && subVal instanceof Map<?, ?>));
                } else {
                    resolvedMap.put(subKey, subVal);
                }
            }
            return resolvedMap;
        }
        return value;
    }

    /**
     * Extracts canonical {@code weaponSounds { swing = [...], impact = [...] }} audio layer lists
     * from {@code source} into {@code target}, resolving entries through {@link HnsSoundHelper}.
     */
    public static void populateCombatSoundLayers(@Nullable JsonObject source, @Nullable Map<String, List<SoundLayer>> target) {
        if (source == null || target == null) {
            return;
        }
        if (!source.has("weaponSounds") || source.get("weaponSounds").isJsonNull()) {
            return;
        }
        JsonElement soundsEl = source.get("weaponSounds");
        if (!soundsEl.isJsonObject()) {
            throw new IllegalArgumentException("'weaponSounds' must be an object block (e.g. weaponSounds { swing = [...], impact = [...] }).");
        }
        HnsComponentSchema<SoundLayer> schema = HnsComponentSchema.of(SoundLayer.class);
        JsonObject soundsObj = soundsEl.getAsJsonObject();
        for (String key : soundsObj.keySet()) {
            JsonElement layerElem = soundsObj.get(key);
            if (layerElem == null || layerElem.isJsonNull()) {
                continue;
            }
            if (!layerElem.isJsonArray()) {
                throw new IllegalArgumentException(
                        "Phase '" + key + "' inside 'weaponSounds' must be an array (e.g. " + key + " = [\"...\"])."
                );
            }
            List<SoundLayer> layerList = target.computeIfAbsent(key, k -> new ArrayList<>());
            SoundLayer.appendLayersFromElement(layerElem, schema, layerList);
        }
    }

    /**
     * Expands any {@link SoundLayer} entries that reference a registered {@link SoundEffectDefinition}
     * into leaf playable {@link SoundLayer} entries with multiplied volume and pitch.
     */
    public static List<SoundLayer> expandSoundLayers(@Nullable List<SoundLayer> layers) {
        if (layers == null || layers.isEmpty()) {
            return List.of();
        }
        List<SoundLayer> expanded = new ArrayList<>();
        Set<ResourceLocation> visiting = new HashSet<>();
        for (SoundLayer layer : layers) {
            appendExpandedLayer(layer, 1.0f, 1.0f, 0, visiting, expanded);
        }
        return expanded;
    }

    private static void appendExpandedLayer(
            @Nullable SoundLayer layer,
            float volumeScale,
            float pitchScale,
            int depth,
            Set<ResourceLocation> visiting,
            List<SoundLayer> out
    ) {
        if (layer == null || layer.sound == null || layer.sound.isBlank()) {
            return;
        }
        float combinedVolume = layer.volume * volumeScale;
        float combinedPitch = layer.pitch * pitchScale;

        SoundEffectDefinition def = depth < MAX_SOUND_EFFECT_DEPTH
                ? SoundEffectDefinition.resolve(layer.sound)
                : null;
        if (def == null || def.getLayers().isEmpty()) {
            out.add(new SoundLayer(layer.sound, combinedPitch, combinedVolume));
            return;
        }
        ResourceLocation defId = def.getId();
        if (defId != null && !visiting.add(defId)) {
            return;
        }
        try {
            float defVolume = combinedVolume * def.getVolume();
            float defPitch = combinedPitch * def.getPitch();
            Map<String, Object> effectiveParams = new LinkedHashMap<>(def.getDeclaredParameters());
            if (layer.paramOverrides != null && !layer.paramOverrides.isEmpty()) {
                effectiveParams.putAll(layer.paramOverrides);
            }
            for (SoundLayer subLayer : def.getLayers()) {
                if (subLayer != null && subLayer.sound != null && effectiveParams.containsKey(subLayer.sound)) {
                    Object paramVal = effectiveParams.get(subLayer.sound);
                    if (paramVal instanceof String resolvedSound) {
                        if (!resolvedSound.isBlank()) {
                            appendExpandedLayer(
                                    new SoundLayer(resolvedSound, subLayer.pitch, subLayer.volume, subLayer.paramOverrides),
                                    defVolume, defPitch, depth + 1, visiting, out
                            );
                        }
                    } else if (paramVal instanceof List<?> soundList) {
                        for (Object item : soundList) {
                            if (item instanceof String resolvedSound && !resolvedSound.isBlank()) {
                                appendExpandedLayer(
                                        new SoundLayer(resolvedSound, subLayer.pitch, subLayer.volume, subLayer.paramOverrides),
                                        defVolume, defPitch, depth + 1, visiting, out
                                );
                            }
                        }
                    }
                } else {
                    appendExpandedLayer(subLayer, defVolume, defPitch, depth + 1, visiting, out);
                }
            }
        } finally {
            if (defId != null) {
                visiting.remove(defId);
            }
        }
    }

    /**
     * Plays all given sound layers (expanding {@link SoundEffectDefinition} references) anchored at {@code anchor}.
     */
    public static void playSoundLayers(
            @Nullable Entity anchor,
            @Nullable List<SoundLayer> layers,
            float volumeScale,
            float basePitch,
            boolean localOnly
    ) {
        if (anchor == null || layers == null || layers.isEmpty()) {
            return;
        }
        for (SoundLayer layer : expandSoundLayers(layers)) {
            if (layer.sound != null && !layer.sound.isEmpty()) {
                HnsSoundManager.playSound(
                        anchor,
                        layer.sound,
                        layer.volume * volumeScale,
                        basePitch * layer.pitch,
                        localOnly
                );
            }
        }
    }

    /**
     * Plays all given sound layers (expanding {@link SoundEffectDefinition} references) at explicit world coordinates.
     */
    public static void playSoundLayersAt(
            @Nullable Entity sourceEntity,
            double x,
            double y,
            double z,
            @Nullable List<SoundLayer> layers,
            float volumeScale,
            float basePitch
    ) {
        if (sourceEntity == null || layers == null || layers.isEmpty()) {
            return;
        }
        for (SoundLayer layer : expandSoundLayers(layers)) {
            if (layer.sound != null && !layer.sound.isEmpty()) {
                HnsSoundManager.playSoundAt(
                        sourceEntity,
                        x, y, z,
                        layer.sound,
                        layer.volume * volumeScale,
                        basePitch * layer.pitch
                );
            }
        }
    }

    /**
     * Routes the script {@code playSound} action through registered {@link SoundEffectDefinition}s first
     * (supporting both ID strings and parameterized {@code sfx_id { volume = ... }} blocks),
     * falling back to direct single-sound playback through {@link HnsSoundManager}.
     */
    public static void playSoundActionWithEffectSupport(
            @Nullable HnsActionContext context,
            @Nullable ActionParams params,
            @Nullable String soundStr,
            float pitch,
            float volume
    ) {
        if (context == null) {
            return;
        }
        String targetSound = soundStr;
        float effectivePitch = pitch;
        float effectiveVolume = volume;
        Map<String, Object> paramOverrides = new LinkedHashMap<>();

        if (params != null && params.getRaw("sound") instanceof Map<?, ?> map) {
            Object idVal = map.get("id");
            if (idVal != null) {
                targetSound = String.valueOf(idVal);
            }
            if (map.get("pitch") instanceof Number n) {
                effectivePitch = n.floatValue();
            }
            if (map.get("volume") instanceof Number n) {
                effectiveVolume = n.floatValue();
            }
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String k = String.valueOf(entry.getKey());
                if (!"id".equals(k) && !"pitch".equals(k) && !"volume".equals(k) && !"sound".equals(k) && entry.getValue() != null) {
                    paramOverrides.put(k, entry.getValue());
                }
            }
        }

        if (targetSound == null || targetSound.isBlank()) {
            return;
        }

        SoundEffectDefinition def = SoundEffectDefinition.resolve(targetSound);
        if (def != null && !def.getLayers().isEmpty()) {
            List<SoundLayer> expanded = expandSoundLayers(List.of(new SoundLayer(targetSound, effectivePitch, effectiveVolume, paramOverrides)));
            for (SoundLayer layer : expanded) {
                HnsSoundManager.playSoundAction(context, params, layer.sound, layer.pitch, layer.volume);
            }
            return;
        }

        HnsSoundManager.playSoundAction(context, params, targetSound, effectivePitch, effectiveVolume);
    }
}
