package net.dndats.hackersandslashers.scripting.loaders;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.script_classes.MobModifiersOverride;
import net.dndats.hnscript.scripting.loaders.HnsScriptReloadListener;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hnscript.utils.FancyLogger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reload listener responsible for loading and resolving prioritized mob behavior overrides from datapacks.
 * Supports {@code .hns} scripts ({@code mob_modifiers { ... }}) and legacy {@code .json} files under
 * {@code mob_behavior_override/} and {@code mob_modifiers/}.
 */
public class MobBehaviorOverrideLoader extends HnsScriptReloadListener {

    public static final MobBehaviorOverrideLoader INSTANCE = new MobBehaviorOverrideLoader();
    private final Map<ResourceLocation, MobModifiersOverride> finalOverrides = new ConcurrentHashMap<>();

    public MobBehaviorOverrideLoader() {
        super("mob_behavior_override", "mob_modifiers", "scripts/mob_behavior_override", "scripts/mob_modifiers", "mob_modifiers");
    }

    @Override
    protected ResourceLocation resolveScriptId(ResourceLocation fileLocation, String baseDirectory) {
        return resolveRelativeScriptId(
                fileLocation,
                "scripts/mob_behavior_override",
                "scripts/mob_modifiers",
                "mob_behavior_override",
                "mob_modifiers"
        );
    }

    @Override
    protected boolean warnOnDuplicateScriptId() {
        return false;
    }

    @Override
    protected boolean shouldReplaceDuplicateEntry(
            ResourceLocation scriptId,
            JsonObject existing,
            JsonObject candidate
    ) {
        HnsObjectSchema<MobModifiersOverride> schema = HnsObjectSchema.of(MobModifiersOverride.class);
        int existingPriority = schema.fromJson(existing).priority;
        int candidatePriority = schema.fromJson(candidate).priority;
        return candidatePriority >= existingPriority;
    }

    /**
     * Looks up a loaded mob behavior override by entity type identifier.
     *
     * @param id Entity type {@link ResourceLocation}.
     * @return The resolved {@link MobModifiersOverride}, or {@code null} if absent.
     */
    public MobModifiersOverride getOverride(ResourceLocation id) {
        return finalOverrides.get(id);
    }

    /**
     * Checks whether a mob behavior override is registered for the given entity type identifier.
     *
     * @param id Entity type {@link ResourceLocation}.
     * @return {@code true} if an override exists.
     */
    public boolean hasOverride(ResourceLocation id) {
        return finalOverrides.containsKey(id);
    }

    /**
     * Returns a shallow copy of all active mob behavior overrides.
     *
     * @return Map of entity type IDs to overrides.
     */
    public Map<ResourceLocation, MobModifiersOverride> getAllOverrides() {
        return Map.copyOf(this.finalOverrides);
    }

    /**
     * Replaces all active mob behavior overrides atomically (used during client synchronization).
     *
     * @param incoming New override entries to apply.
     */
    public void replaceAll(Map<ResourceLocation, MobModifiersOverride> incoming) {
        replaceMapContents(this.finalOverrides, incoming != null ? incoming : Map.of());
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> resourceLocationJsonElementMap,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profilerFiller) {
        Map<ResourceLocation, MobModifiersOverride> candidates = new HashMap<>();
        HnsObjectSchema<MobModifiersOverride> schema = HnsObjectSchema.of(MobModifiersOverride.class);
        resourceLocationJsonElementMap.forEach((fileId, json) -> {
            try {
                if (!json.isJsonObject()) {
                    return;
                }
                ParsedHnsScript parsed = getParsedScript(fileId);
                MobModifiersOverride newOverride = parsed != null
                        ? schema.fromParsedScript(parsed, fileId)
                        : schema.fromJson(json.getAsJsonObject(), fileId);
                newOverride.setId(fileId);
                HackersAndSlashers.LOGGER.info("Mob override loaded with priority {}", newOverride.priority);

                MobModifiersOverride existingCandidate = candidates.get(fileId);
                if (existingCandidate == null || newOverride.priority > existingCandidate.priority) {
                    candidates.put(fileId, newOverride);
                }

            } catch (Exception e) {
                FancyLogger.recordDatapackError("MOB_BEHAVIOR_PARSE", fileId.toString(), "Script/JSON parsing error: " + e.getMessage(), "Check mob behavior override syntax.");
            }
        });

        replaceMapContents(this.finalOverrides, candidates);

        HackersAndSlashers.LOGGER.info("Loaded {} prioritized mob behavior overrides.", this.finalOverrides.size());
    }
}
