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
            "sound",
            "customSound",
            "baseSound",
            "swingSound",
            "impactSound",
            "chargeSound",
            "releaseSound"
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
     * Extracts combat sound {@code sounds} blocks, arrays, scalar strings, and canonical shorthand keys
     * ({@code swingSound}, {@code impactSound}, {@code chargeSound}, {@code releaseSound})
     * into {@code target}, resolving entries through {@link HnsSoundHelper}.
     */
    public static void populateCombatSoundLayers(@Nullable JsonObject source, @Nullable Map<String, List<SoundLayer>> target) {
        if (source == null || target == null) {
            return;
        }
        addScalarCombatSound(source, "swingSound", "swing", target);
        addScalarCombatSound(source, "impactSound", "impact", target);
        addScalarCombatSound(source, "chargeSound", "charge", target);
        addScalarCombatSound(source, "releaseSound", "release", target);

        if (!source.has("sounds") || source.get("sounds").isJsonNull()) {
            return;
        }
        JsonElement soundsEl = source.get("sounds");
        HnsComponentSchema<SoundLayer> schema = HnsComponentSchema.of(SoundLayer.class);
        if (soundsEl.isJsonArray() || (soundsEl.isJsonPrimitive() && soundsEl.getAsJsonPrimitive().isString())) {
            SoundLayer.appendLayersFromElement(soundsEl, schema, target.computeIfAbsent("swing", k -> new ArrayList<>()));
        } else if (soundsEl.isJsonObject()) {
            JsonObject soundsObj = soundsEl.getAsJsonObject();
            if (soundsObj.has("sound")) {
                SoundLayer.appendLayersFromElement(soundsObj, schema, target.computeIfAbsent("swing", k -> new ArrayList<>()));
                return;
            }
            for (String key : soundsObj.keySet()) {
                JsonElement layerElem = soundsObj.get(key);
                if (layerElem == null || layerElem.isJsonNull()) {
                    continue;
                }
                List<SoundLayer> layerList = target.computeIfAbsent(key, k -> new ArrayList<>());
                SoundLayer.appendLayersFromElement(layerElem, schema, layerList);
            }
        }
    }

    private static void addScalarCombatSound(
            JsonObject source,
            String jsonKey,
            String phaseKey,
            Map<String, List<SoundLayer>> target
    ) {
        if (source.has(jsonKey) && !source.get(jsonKey).isJsonNull()) {
            List<SoundLayer> parsed = new ArrayList<>();
            SoundLayer.appendLayersFromElement(source.get(jsonKey), null, parsed);
            if (!parsed.isEmpty()) {
                target.computeIfAbsent(phaseKey, k -> new ArrayList<>()).addAll(parsed);
            }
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
