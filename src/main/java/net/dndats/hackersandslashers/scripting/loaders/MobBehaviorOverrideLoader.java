package net.dndats.hackersandslashers.scripting.loaders;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.script_classes.MobModifiersOverride;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reload listener responsible for loading and resolving prioritized mob behavior overrides from datapacks.
 */
public class MobBehaviorOverrideLoader extends SimpleJsonResourceReloadListener {

    public static final Gson GSON = new GsonBuilder().create();
    public static final MobBehaviorOverrideLoader INSTANCE = new MobBehaviorOverrideLoader();
    private final Map<ResourceLocation, MobModifiersOverride> finalOverrides = new ConcurrentHashMap<>();

    public MobBehaviorOverrideLoader() {
        super(GSON, "mob_behavior_override");
    }

    public MobModifiersOverride getOverride(ResourceLocation id) {
        return finalOverrides.get(id);
    }

    public boolean hasOverride(ResourceLocation id) {
        return finalOverrides.containsKey(id);
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> resourceLocationJsonElementMap,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profilerFiller) {
        Map<ResourceLocation, MobModifiersOverride> candidates = new HashMap<>();
        resourceLocationJsonElementMap.forEach((fileId, json) -> {
            try {
                MobModifiersOverride newOverride = MobModifiersOverride.fromJson(json.getAsJsonObject());
                HackersAndSlashers.LOGGER.info("Mob override loaded with priority {}", newOverride.priority);

                MobModifiersOverride existingCandidate = candidates.get(fileId);

                if (existingCandidate == null || newOverride.priority < existingCandidate.priority) {
                    candidates.put(fileId, newOverride);
                }

            } catch (Exception e) {
                FancyLogger.recordDatapackError("MOB_BEHAVIOR_PARSE", fileId.toString(), "JSON parsing error: " + e.getMessage(), "Check mob behavior override syntax.");
            }
        });

        HnsScriptReloadListener.replaceMapContents(this.finalOverrides, candidates);

        HackersAndSlashers.LOGGER.info("Loaded {} prioritized mob behavior overrides.", this.finalOverrides.size());
    }
}