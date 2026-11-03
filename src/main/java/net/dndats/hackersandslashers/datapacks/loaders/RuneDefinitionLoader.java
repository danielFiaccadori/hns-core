package net.dndats.hackersandslashers.datapacks.loaders;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.datapacks.interpreter.HnsExtensionInterpreter;
import net.dndats.hackersandslashers.datapacks.models.RuneDefinition;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.CombatEventParser;
import net.dndats.hackersandslashers.utils.helper.ResourceHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.io.InputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Reload listener responsible for loading and caching custom rune definitions from datapacks.
 * Supports .hns scripts with fallback to legacy .json.
 */
public class RuneDefinitionLoader extends HnsScriptReloadListener {

    public static final Gson GSON = new GsonBuilder().create();
    public static final RuneDefinitionLoader INSTANCE = new RuneDefinitionLoader();

    public final Map<ResourceLocation, RuneDefinition> runes = new HashMap<>();

    public RuneDefinitionLoader() {
        super("augments/runes");
        loadBuiltinFallbackRunes();
    }

    /**
     * Attempts to preload built-in runes from mod resources to ensure availability prior to world load.
     */
    private void loadBuiltinFallbackRunes() {
        for (String runeName : new String[]{"fire_rune", "water_rune", "earth_rune"}) {
            InputStream rawStream = getClass().getResourceAsStream("/data/hackersandslashers/augments/runes/" + runeName + ".hns");
            if (rawStream == null) {
                rawStream = getClass().getResourceAsStream("/data/hackersandslashers/augments/runes/" + runeName + ".json");
            }

            if (rawStream != null) {
                try (InputStream stream = rawStream) {
                    JsonObject json = HnsExtensionInterpreter.interpret(stream, runeName);
                    if (json != null) {
                        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, runeName);
                        RuneDefinition def = RuneDefinition.fromJson(id, json);

                        String itemTex = def.itemTexture();
                        if (itemTex != null && !ResourceHelper.isBase64Image(itemTex)) {
                            ResourceLocation resolvedLocation = ResourceHelper.resolvePath(id, itemTex);
                            if (resolvedLocation != null) {
                                String base64 = ResourceHelper.readAsBase64(null, resolvedLocation);
                                if (base64 != null) {
                                    itemTex = base64;
                                }
                            }
                        }

                        String decorator = def.runeTooltipNameDecorator();
                        if (decorator != null && !ResourceHelper.isBase64Image(decorator)) {
                            ResourceLocation resolvedLocation = ResourceHelper.resolvePath(id, decorator);
                            if (resolvedLocation != null) {
                                String base64 = ResourceHelper.readAsBase64(null, resolvedLocation);
                                if (base64 != null) {
                                    decorator = base64;
                                }
                            }
                        }

                        def = new RuneDefinition(def.id(), def.name(), def.colorModifier(), itemTex, decorator, def.tooltipAbilities(), def.attackEvents());
                        runes.put(id, def);
                    }
                } catch (Exception e) {
                    HackersAndSlashers.LOGGER.debug("Could not preload built-in {}: {}", runeName, e.getMessage());
                }
            }
        }
    }

    /**
     * Resolves a rune definition by its identifier.
     *
     * @param id The ResourceLocation identifier of the rune.
     * @return The resolved definition or null if not found.
     */
    public RuneDefinition getRune(ResourceLocation id) {
        if (id == null) return null;
        return runes.get(id);
    }

    /**
     * Resolves a rune definition by string ID.
     *
     * @param idString The identifier string.
     * @return The resolved definition or null if not found.
     */
    public static RuneDefinition getRune(String idString) {
        if (idString == null || idString.isEmpty()) return null;
        ResourceLocation id = idString.contains(":")
                ? ResourceLocation.parse(idString)
                : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, idString);
        return INSTANCE.runes.get(id);
    }

    /**
     * Checks if a rune with the given ID exists.
     *
     * @param id The ResourceLocation of the rune.
     * @return True if registered, false otherwise.
     */
    public boolean hasRune(ResourceLocation id) {
        return runes.containsKey(id);
    }

    /**
     * Returns an unmodifiable view of all registered runes.
     *
     * @return Map of registered runes.
     */
    public Map<ResourceLocation, RuneDefinition> getAllRunes() {
        return Collections.unmodifiableMap(runes);
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> map,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        CombatEventParser.clearCache();
        runes.clear();

        map.forEach((id, json) -> {
            try {
                if (json.isJsonObject()) {
                    RuneDefinition def = RuneDefinition.fromJson(id, json.getAsJsonObject());

                    String itemTex = def.itemTexture();
                    if (itemTex != null && !ResourceHelper.isBase64Image(itemTex)) {
                        ResourceLocation resolvedLocation = ResourceHelper.resolvePath(id, itemTex);
                        if (resolvedLocation != null) {
                            String base64 = ResourceHelper.readAsBase64(resourceManager, resolvedLocation);
                            if (base64 != null) {
                                itemTex = base64;
                            } else {
                                itemTex = resolvedLocation.toString();
                            }
                        }
                    }

                    String decorator = def.runeTooltipNameDecorator();
                    if (decorator != null && !ResourceHelper.isBase64Image(decorator)) {
                        ResourceLocation resolvedLocation = ResourceHelper.resolvePath(id, decorator);
                        if (resolvedLocation != null) {
                            String base64 = ResourceHelper.readAsBase64(resourceManager, resolvedLocation);
                            if (base64 != null) {
                                decorator = base64;
                            } else {
                                decorator = resolvedLocation.toString();
                            }
                        }
                    }

                    def = new RuneDefinition(def.id(), def.name(), def.colorModifier(), itemTex, decorator, def.tooltipAbilities(), def.attackEvents());
                    runes.put(id, def);
                }
            } catch (Exception e) {
                FancyLogger.recordDatapackError("RUNE_PARSE", id.toString(),
                        "JSON parsing error: " + e.getMessage(), "Check JSON syntax and field types.");
            }
        });

        HackersAndSlashers.LOGGER.info("Loaded {} rune definitions from datapacks", runes.size());
    }
}
