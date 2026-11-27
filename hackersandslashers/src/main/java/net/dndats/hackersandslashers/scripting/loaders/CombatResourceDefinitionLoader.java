package net.dndats.hackersandslashers.scripting.loaders;

import net.dndats.hnscript.scripting.loaders.HnsScriptReloadListener;

import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hackersandslashers.scripting.script_classes.CombatResourceDefinition;
import net.dndats.hnscript.utils.FancyLogger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reload listener loading data-driven {@link CombatResourceDefinition} files from datapacks
 * under {@code data/<namespace>/resources/*.hns} (as well as {@code combat_resources/}).
 */
public class CombatResourceDefinitionLoader extends HnsScriptReloadListener {

    public static final CombatResourceDefinitionLoader INSTANCE = new CombatResourceDefinitionLoader();

    public final Map<ResourceLocation, CombatResourceDefinition> definitions = new ConcurrentHashMap<>();

    public CombatResourceDefinitionLoader() {
        super("scripts/resources", "resource");
    }

    @Nullable
    public CombatResourceDefinition getDefinition(@Nullable ResourceLocation id) {
        return id != null ? this.definitions.get(id) : null;
    }

    public Map<ResourceLocation, CombatResourceDefinition> getAllDefinitions() {
        return Collections.unmodifiableMap(this.definitions);
    }

    /**
     * Atomically replaces all loaded datapack resource definitions and notifies
     * {@link CombatResourceRegistry} while preserving native/IMC resource providers.
     *
     * @param loaded New definitions map to apply.
     */
    public synchronized void replaceAll(@Nullable Map<ResourceLocation, CombatResourceDefinition> loaded) {
        this.definitions.clear();
        if (loaded != null) {
            this.definitions.putAll(loaded);
        }
        CombatResourceRegistry.replaceDatapackDefinitions(this.definitions);
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> map,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        Map<ResourceLocation, CombatResourceDefinition> loaded = new HashMap<>();

        map.forEach((rawId, json) -> {
            try {
                if (json == null || !json.isJsonObject()) {
                    return;
                }
                ParsedHnsScript parsed = getParsedScript(rawId);
                HnsObjectSchema<CombatResourceDefinition> schema = HnsObjectSchema.of(CombatResourceDefinition.class);
                CombatResourceDefinition def = parsed != null
                        ? schema.fromParsedScript(parsed, rawId)
                        : schema.fromJson(json.getAsJsonObject(), rawId);
                if (def != null && def.getId() != null) {
                    loaded.put(def.getId(), def);
                }
            } catch (Exception e) {
                FancyLogger.recordDatapackError(
                        "RESOURCE_ERROR",
                        rawId.toString(),
                        "Failed parsing resource definition: " + e.getMessage(),
                        "Ensure resource block defines setup { id = \"namespace:name\" }."
                );
            }
        });

        replaceAll(loaded);
        HackersAndSlashers.LOGGER.info("Loaded {} data-driven combat resource definitions from datapacks", this.definitions.size());
    }
}
