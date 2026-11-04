package net.dndats.hackersandslashers.scripting.loaders;

import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.scripting.script_classes.CombatScript;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reload listener responsible for loading and caching combat scripts from datapacks.
 * Scans data/[modid]/combat_scripts/ for .hns scripts (with .json fallback).
 */
public class CombatScriptLoader extends HnsScriptReloadListener {

    public static final CombatScriptLoader INSTANCE = new CombatScriptLoader();

    public final Map<ResourceLocation, CombatScript> scripts = new ConcurrentHashMap<>();
    public final Map<ResourceLocation, CombatScript> overrides = scripts;

    public CombatScriptLoader() {
        super("combat_scripts");
    }

    public CombatScript getScript(ResourceLocation id) {
        return scripts.get(id);
    }

    public boolean hasScript(ResourceLocation id) {
        return scripts.containsKey(id);
    }

    public CombatScript getOverride(ResourceLocation id) {
        return getScript(id);
    }

    public boolean hasOverride(ResourceLocation id) {
        return hasScript(id);
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> map,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        Map<ResourceLocation, CombatScript> newScripts = new HashMap<>();

        map.forEach((id, json) -> {
            try {
                CombatScript script = CombatScript.fromJson(json.getAsJsonObject());
                newScripts.put(id, script);
            } catch (Exception e) {
                FancyLogger.recordDatapackError("COMBAT_SCRIPT_PARSE", id.toString(), "Script parsing error: " + e.getMessage(), "Check combat script syntax and field types.");
            }
        });

        scripts.clear();
        scripts.putAll(newScripts);
        ItemHelper.clearPresetCache();
    }
}
