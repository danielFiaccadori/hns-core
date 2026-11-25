package net.dndats.hackersandslashers.utils.helper;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.loaders.PlayerVfxLoader;
import net.dndats.hackersandslashers.scripting.loaders.WorldVfxLoader;
import net.dndats.hackersandslashers.scripting.script_classes.VisualEffectDefinition;
import net.dndats.hnscript.utils.helper.ScriptIdHelper;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.function.Function;

/**
 * Stateless utility helper for resolving reusable {@code player_vfx} and {@code world_vfx} references
 * ({@code vfx = "namespace:id"} or {@code vfx = vfx_id { param = value }}) and merging
 * {@code param var} defaults with caller overrides.
 */
public final class VfxDefinitionHelper {

    private static final Gson GSON = new Gson();

    private VfxDefinitionHelper() {
    }

    /**
     * Resolves {@code vfx} against {@link PlayerVfxLoader} and merges definition defaults with caller overrides.
     *
     * @param callerParams Raw action parameters supplied by the caller script.
     * @return Merged parameters JSON, or {@code callerParams} untouched if no {@code vfx} key is present.
     */
    @Nullable
    public static JsonObject resolvePlayerVfxParams(@Nullable JsonObject callerParams) {
        return resolveDefinitionParams(callerParams, PlayerVfxLoader::resolve, "player_vfx");
    }

    /**
     * Resolves {@code vfx} against {@link WorldVfxLoader} and merges definition defaults with caller overrides.
     *
     * @param callerParams Raw action parameters supplied by the caller script.
     * @return Merged parameters JSON, or {@code callerParams} untouched if no {@code vfx} key is present.
     */
    @Nullable
    public static JsonObject resolveWorldVfxParams(@Nullable JsonObject callerParams) {
        return resolveDefinitionParams(callerParams, WorldVfxLoader::resolve, "world_vfx");
    }

    /**
     * Resolves a {@link VisualEffectDefinition} when {@code vfx} is specified in {@code callerParams}
     * (either as a string/path reference or a parameterized object {@code { "id": ..., ... }})
     * and merges {@code declaredParameters}, the definition's base payload, inline object overrides,
     * and sibling caller overrides in priority order.
     *
     * @param callerParams Raw action parameters supplied by the caller script.
     * @param lookup       Registry lookup function keyed by normalized VFX ID string.
     * @param categoryName Human-readable category name for diagnostics.
     * @return Merged parameters JSON, or {@code callerParams} untouched if inline or unresolved.
     */
    @Nullable
    public static JsonObject resolveDefinitionParams(
            @Nullable JsonObject callerParams,
            Function<String, ? extends VisualEffectDefinition> lookup,
            String categoryName
    ) {
        if (callerParams == null || !callerParams.has("vfx") || callerParams.get("vfx").isJsonNull()) {
            return callerParams;
        }

        JsonElement vfxElem = callerParams.get("vfx");
        String rawId = null;
        JsonObject inlineObjectOverrides = null;

        if (vfxElem.isJsonPrimitive()) {
            rawId = vfxElem.getAsString();
        } else if (vfxElem.isJsonObject()) {
            JsonObject vfxObj = vfxElem.getAsJsonObject();
            if (vfxObj.has("id") && vfxObj.get("id").isJsonPrimitive()) {
                rawId = vfxObj.get("id").getAsString();
            }
            inlineObjectOverrides = vfxObj;
        }

        ResourceLocation resolvedId = ScriptIdHelper.resolveScriptId(rawId);
        if (resolvedId == null) {
            return callerParams;
        }

        VisualEffectDefinition def = lookup.apply(resolvedId.toString());
        if (def == null) {
            HackersAndSlashers.LOGGER.warn("Referenced {} '{}' was not found in loader registry", categoryName, resolvedId);
            return callerParams;
        }

        JsonObject merged = new JsonObject();

        // 1. Seed declared param var defaults lowest priority
        for (Map.Entry<String, Object> param : def.getDeclaredParameters().entrySet()) {
            if (param.getValue() != null) {
                merged.add(param.getKey(), GSON.toJsonTree(param.getValue()));
            }
        }

        // 2. Apply base definition setup/root payload
        JsonObject basePayload = def.toPayloadJson();
        for (Map.Entry<String, JsonElement> entry : basePayload.entrySet()) {
            merged.add(entry.getKey(), entry.getValue().deepCopy());
        }

        // 3. Apply inline overrides inside vfx = my_vfx { scale = ... }
        if (inlineObjectOverrides != null) {
            for (Map.Entry<String, JsonElement> entry : inlineObjectOverrides.entrySet()) {
                if (!"id".equals(entry.getKey())) {
                    merged.add(entry.getKey(), entry.getValue().deepCopy());
                }
            }
        }

        // 4. Overlay sibling caller parameters
        for (Map.Entry<String, JsonElement> entry : callerParams.entrySet()) {
            if (!"vfx".equals(entry.getKey())) {
                merged.add(entry.getKey(), entry.getValue().deepCopy());
            }
        }

        return merged;
    }
}
