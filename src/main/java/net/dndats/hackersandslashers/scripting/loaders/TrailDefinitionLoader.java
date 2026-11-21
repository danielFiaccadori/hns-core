package net.dndats.hackersandslashers.scripting.loaders;

import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reload listener responsible for loading weapon VFX (trail) definitions from .hns scripts or legacy .json files.
 * Scans 'weapon_vfx/', 'scripts/weapon_vfx/', 'hackersandslashers/weapon_vfx/', 'scripting/weapon_vfx/', and 'scripts/'.
 */
public class TrailDefinitionLoader extends HnsScriptReloadListener {

    public static final TrailDefinitionLoader INSTANCE = new TrailDefinitionLoader();

    public final Map<ResourceLocation, TrailDefinition> trails = new ConcurrentHashMap<>();

    public TrailDefinitionLoader() {
        super("weapon_vfx", "weapon_vfx", "scripts/weapon_vfx", "hackersandslashers/weapon_vfx", "scripting/weapon_vfx");
    }

    public TrailDefinition getTrail(ResourceLocation id) {
        if (id == null) return null;
        return trails.get(id);
    }

    public boolean hasTrail(ResourceLocation id) {
        return id != null && trails.containsKey(id);
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> map,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        Map<ResourceLocation, TrailDefinition> loaded = new HashMap<>();

        map.forEach((id, json) -> {
            try {
                if (json.isJsonObject()) {
                    TrailDefinition def = TrailDefinition.fromJson(json.getAsJsonObject());
                    def.setId(id);
                    def.populateFromParsedScript(getParsedScript(id));
                    loaded.put(id, def);
                }
            } catch (Exception e) {
                FancyLogger.recordDatapackError("TRAIL_PARSE", id.toString(),
                        "Trail parsing error: " + e.getMessage(), "Check trail definition syntax.");
            }
        });

        replaceMapContents(trails, loaded);
        HackersAndSlashers.LOGGER.info("Loaded {} weapon trail definitions from datapacks", trails.size());
    }
}
