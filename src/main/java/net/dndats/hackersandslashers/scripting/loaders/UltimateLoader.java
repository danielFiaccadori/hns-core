package net.dndats.hackersandslashers.scripting.loaders;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.dndats.hackersandslashers.scripting.script_classes.UltimateAbility;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reload listener responsible for discovering, compiling, and registering UltimateAbility definitions from datapacks.
 * Scans 'ultimates/', 'ultimate/', 'scripting/ultimates/', and 'scripting/' directories.
 */
public class UltimateLoader extends HnsScriptReloadListener {

    public static final UltimateLoader INSTANCE = new UltimateLoader();

    public final Map<ResourceLocation, UltimateAbility> ultimates = new ConcurrentHashMap<>();

    public UltimateLoader() {
        super("ultimates", "ultimate", "scripting/ultimates", "scripting");
    }

    public UltimateAbility getUltimate(ResourceLocation id) {
        if (id == null) return null;
        return ultimates.get(id);
    }

    public boolean hasUltimate(ResourceLocation id) {
        return id != null && ultimates.containsKey(id);
    }

    public Map<ResourceLocation, UltimateAbility> getAllUltimates() {
        return Collections.unmodifiableMap(ultimates);
    }

    public void registerUltimate(UltimateAbility ability) {
        if (ability != null && ability.getId() != null) {
            ultimates.put(ability.getId(), ability);
        }
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> map,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        Map<ResourceLocation, UltimateAbility> loaded = new HashMap<>();

        map.forEach((rawId, json) -> {
            try {
                if (json.isJsonObject()) {
                    JsonObject jsonObj = json.getAsJsonObject();
                    String path = rawId.getPath();
                    if (path.contains("/")) {
                        path = path.substring(path.lastIndexOf('/') + 1);
                    }

                    ResourceLocation cleanId = ResourceLocation.fromNamespaceAndPath(rawId.getNamespace(), path);
                    UltimateAbility ability = UltimateAbility.fromJson(jsonObj);
                    ability.setId(cleanId);

                    ParsedHnsScript parsed = getParsedScript(rawId);
                    if (parsed == null) {
                        parsed = getParsedScript(cleanId);
                    }
                    if (parsed != null) {
                        ability.populateFromParsedScript(parsed);
                    }

                    loaded.put(cleanId, ability);
                }
            } catch (Exception e) {
                FancyLogger.recordDatapackError("ULTIMATE_PARSE", rawId.toString(), "Ultimate parsing error: " + e.getMessage(), "Check ultimate script syntax.");
            }
        });
        replaceMapContents(ultimates, loaded);
        HackersAndSlashers.LOGGER.info("Loaded {} ultimate abilities from datapacks", ultimates.size());
    }
}
