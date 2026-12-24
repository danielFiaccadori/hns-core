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

public final class VfxDefinitionHelper {

    private static final Gson GSON = new Gson();

    private VfxDefinitionHelper() {
    }

    @Nullable
    public static JsonObject resolvePlayerVfxParams(@Nullable JsonObject callerParams) {
        return resolveDefinitionParams(callerParams, PlayerVfxLoader::resolve, "player_vfx");
    }

    @Nullable
    public static JsonObject resolveWorldVfxParams(@Nullable JsonObject callerParams) {
        return resolveDefinitionParams(callerParams, WorldVfxLoader::resolve, "world_vfx");
    }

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

        // Seed declared param var defaults lowest priority
        for (Map.Entry<String, Object> param : def.getDeclaredParameters().entrySet()) {
            if (param.getValue() != null) {
                merged.add(param.getKey(), GSON.toJsonTree(param.getValue()));
            }
        }

        // Apply base definition setup/root payload
        JsonObject basePayload = def.toPayloadJson();
        for (Map.Entry<String, JsonElement> entry : basePayload.entrySet()) {
            merged.add(entry.getKey(), entry.getValue().deepCopy());
        }

        // Apply inline overrides inside vfx = my_vfx { scale = ... }
        if (inlineObjectOverrides != null) {
            for (Map.Entry<String, JsonElement> entry : inlineObjectOverrides.entrySet()) {
                if (!"id".equals(entry.getKey())) {
                    merged.add(entry.getKey(), entry.getValue().deepCopy());
                }
            }
        }

        // Overlay sibling caller parameters
        for (Map.Entry<String, JsonElement> entry : callerParams.entrySet()) {
            if (!"vfx".equals(entry.getKey())) {
                merged.add(entry.getKey(), entry.getValue().deepCopy());
            }
        }

        return merged;
    }
}
