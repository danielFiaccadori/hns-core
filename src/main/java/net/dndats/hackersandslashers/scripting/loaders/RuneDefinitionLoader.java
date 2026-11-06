package net.dndats.hackersandslashers.scripting.loaders;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.enums.AugmentType;
import net.dndats.hackersandslashers.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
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
 * Reload listener responsible for loading and caching custom augment (rune and fragment) definitions from datapacks.
 * Supports .hns scripts with fallback to legacy .json inside data/&lt;namespace&gt;/augments/runes and augments/fragments.
 */
public class RuneDefinitionLoader extends HnsScriptReloadListener {

    public static final Gson GSON = new GsonBuilder().create();
    public static final RuneDefinitionLoader INSTANCE = new RuneDefinitionLoader();

    public final Map<ResourceLocation, RuneDefinition> runes = new HashMap<>();

    public RuneDefinitionLoader() {
        super("augments", "augment");
        loadBuiltinFallbackRunes();
    }

    /**
     * Attempts to preload built-in runes and fragments from mod resources to ensure availability prior to world load.
     */
    private void loadBuiltinFallbackRunes() {
        preloadBuiltinEntry("runes/fire_rune", "fire_rune", AugmentType.RUNE);
        preloadBuiltinEntry("runes/echo_rune", "echo_rune", AugmentType.RUNE);
        preloadBuiltinEntry("fragments/fury_fragment", "fury_fragment", AugmentType.FRAGMENT);
        preloadBuiltinEntry("fragments/precision_fragment", "precision_fragment", AugmentType.FRAGMENT);
    }

    private void preloadBuiltinEntry(String subPath, String idName, AugmentType defaultType) {
        InputStream rawStream = getClass().getResourceAsStream("/data/hackersandslashers/augments/" + subPath + ".hns");
        if (rawStream == null) {
            rawStream = getClass().getResourceAsStream("/data/hackersandslashers/augments/" + subPath + ".json");
        }

        if (rawStream != null) {
            try (InputStream stream = rawStream) {
                ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(stream, idName);
                if (parsed != null) {
                    JsonObject json = parsed.rootObject();
                    if (!json.has("type")) {
                        json.addProperty("type", defaultType.name());
                    }
                    ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, idName);
                    RuneDefinition def = RuneDefinition.fromJson(id, json);
                    def.populateFromParsedScript(parsed);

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

                    def.setItemTexture(itemTex);
                    def.setRuneTooltipNameDecorator(decorator);
                    runes.put(id, def);
                }
            } catch (Exception e) {
                HackersAndSlashers.LOGGER.debug("Could not preload built-in {}: {}", idName, e.getMessage());
            }
        }
    }

    /**
     * Resolves an augment definition by its identifier.
     *
     * @param id The ResourceLocation identifier of the augment.
     * @return The resolved definition or null if not found.
     */
    public RuneDefinition getRune(ResourceLocation id) {
        if (id == null) return null;
        return runes.get(id);
    }

    /**
     * Resolves an augment definition by string ID.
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
     * Checks if an augment with the given ID exists.
     *
     * @param id The ResourceLocation of the augment.
     * @return True if registered, false otherwise.
     */
    public boolean hasRune(ResourceLocation id) {
        return runes.containsKey(id);
    }

    /**
     * Returns an unmodifiable view of all registered augments.
     *
     * @return Map of registered augments.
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

        map.forEach((rawId, json) -> {
            try {
                if (json.isJsonObject()) {
                    JsonObject jsonObj = json.getAsJsonObject();
                    String path = rawId.getPath();
                    AugmentType inferredType = AugmentType.RUNE;

                    // 1. Check explicit type in script/json
                    if (jsonObj.has("type")) {
                        inferredType = AugmentType.fromString(jsonObj.get("type").getAsString());
                    } else if (jsonObj.has("augment_type")) {
                        inferredType = AugmentType.fromString(jsonObj.get("augment_type").getAsString());
                    } else {
                        // 2. Infer from parsed script source path or ID
                        ParsedHnsScript parsed = getParsedScript(rawId);
                        String source = parsed != null ? parsed.sourceName().toLowerCase() : path.toLowerCase();
                        if (source.contains("fragment") || source.contains("shard")) {
                            inferredType = AugmentType.FRAGMENT;
                        } else {
                            inferredType = AugmentType.RUNE;
                        }
                    }

                    if (path.startsWith("fragments/")) {
                        inferredType = AugmentType.FRAGMENT;
                        path = path.substring("fragments/".length());
                    } else if (path.startsWith("shards/")) {
                        inferredType = AugmentType.FRAGMENT;
                        path = path.substring("shards/".length());
                    } else if (path.startsWith("runes/")) {
                        inferredType = AugmentType.RUNE;
                        path = path.substring("runes/".length());
                    }

                    if (!jsonObj.has("type")) {
                        jsonObj.addProperty("type", inferredType.name());
                    }

                    ResourceLocation id = ResourceLocation.fromNamespaceAndPath(rawId.getNamespace(), path);
                    RuneDefinition def = RuneDefinition.fromJson(id, jsonObj);
                    ParsedHnsScript parsed = getParsedScript(rawId);
                    if (parsed == null) {
                        parsed = getParsedScript(id);
                    }
                    if (parsed != null) {
                        def.populateFromParsedScript(parsed);
                    }

                    String itemTex = def.itemTexture();
                    if (itemTex != null && !ResourceHelper.isBase64Image(itemTex)) {
                        ResourceLocation resolvedLocation = ResourceHelper.resolvePath(rawId, itemTex);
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
                        ResourceLocation resolvedLocation = ResourceHelper.resolvePath(rawId, decorator);
                        if (resolvedLocation != null) {
                            String base64 = ResourceHelper.readAsBase64(resourceManager, resolvedLocation);
                            if (base64 != null) {
                                decorator = base64;
                            } else {
                                decorator = resolvedLocation.toString();
                            }
                        }
                    }

                    def.setItemTexture(itemTex);
                    def.setRuneTooltipNameDecorator(decorator);
                    runes.put(id, def);
                }
            } catch (Exception e) {
                FancyLogger.recordDatapackError("RUNE_PARSE", rawId.toString(),
                        "JSON parsing error: " + e.getMessage(), "Check JSON syntax and field types.");
            }
        });

        if (runes.isEmpty()) {
            HackersAndSlashers.LOGGER.warn("No augment definitions found in datapacks; reloading built-in fallbacks.");
            loadBuiltinFallbackRunes();
        }

        HackersAndSlashers.LOGGER.info("Loaded {} augment definitions from datapacks", runes.size());
    }
}
