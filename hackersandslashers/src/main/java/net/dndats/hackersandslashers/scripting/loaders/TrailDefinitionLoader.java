package net.dndats.hackersandslashers.scripting.loaders;

import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hnscript.scripting.loaders.HnsScriptReloadListener;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hnscript.utils.FancyLogger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class TrailDefinitionLoader extends HnsScriptReloadListener {

    public static final TrailDefinitionLoader INSTANCE = new TrailDefinitionLoader();

    public final Map<ResourceLocation, TrailDefinition> trails = new ConcurrentHashMap<>();

    public TrailDefinitionLoader() {
        super("scripts/weapon_vfx", "weapon_vfx");
    }

    @Nullable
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
                    HnsObjectSchema<TrailDefinition> schema = HnsObjectSchema.of(TrailDefinition.class);
                    ParsedHnsScript parsed = getParsedScript(id);
                    TrailDefinition def = parsed != null
                            ? schema.fromParsedScript(parsed, id)
                            : schema.fromJson(json.getAsJsonObject(), id);
                    def.setId(id);
                    loaded.put(id, def);
                }
            } catch (Exception e) {
                FancyLogger.recordDatapackError("TRAIL_PARSE", id.toString(),
                        "Trail parsing error: " + e.getMessage(), "Check weapon_vfx definition syntax.");
            }
        });

        replaceMapContents(trails, loaded);
        HackersAndSlashers.LOGGER.info("Loaded {} weapon_vfx definitions from datapacks", trails.size());
    }
}
