package net.dndats.hackersandslashers.scripting.loaders;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hnscript.scripting.execution.PublicScriptRegistry;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.loaders.HnsScriptReloadListener;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hnscript.utils.FancyLogger;
import net.dndats.hnscript.utils.FancyPathParser;
import net.dndats.hnscript.utils.helper.CombatEventParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class RuneDefinitionLoader extends HnsScriptReloadListener {

    public static final Gson GSON = new GsonBuilder().create();
    public static final RuneDefinitionLoader INSTANCE = new RuneDefinitionLoader();

    private static final List<String> AUGMENT_SUBDIR_PREFIXES = List.of("fragments/", "shards/", "runes/");

    public final Map<ResourceLocation, RuneDefinition> runes = new ConcurrentHashMap<>();

    public RuneDefinitionLoader() {
        super("scripts/augments", "augment");
    }

    public RuneDefinition getRune(ResourceLocation id) {
        if (id == null) return null;
        return runes.get(id);
    }

    public static RuneDefinition getRune(String idString) {
        if (idString == null || idString.isEmpty()) return null;
        ResourceLocation id = idString.contains(":")
                ? ResourceLocation.parse(idString)
                : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, idString);
        return INSTANCE.runes.get(id);
    }

    public boolean hasRune(ResourceLocation id) {
        return runes.containsKey(id);
    }

    public Map<ResourceLocation, RuneDefinition> getAllRunes() {
        return Collections.unmodifiableMap(runes);
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> map,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        CombatEventParser.clearCache();
        Map<ResourceLocation, RuneDefinition> loaded = new HashMap<>();
        HnsObjectSchema<RuneDefinition> schema = HnsObjectSchema.of(RuneDefinition.class);

        FancyPathParser.withResourceManager(resourceManager, () -> map.forEach((rawId, json) -> {
            try {
                if (json.isJsonObject()) {
                    JsonObject jsonObj = json.getAsJsonObject();
                    String path = normalizeAugmentPath(rawId.getPath());

                    ResourceLocation id = ResourceLocation.fromNamespaceAndPath(rawId.getNamespace(), path);
                    ParsedHnsScript parsed = getParsedScript(rawId);
                    if (parsed == null) {
                        parsed = getParsedScript(id);
                    }
                    RuneDefinition def = parsed != null
                            ? schema.fromParsedScript(parsed, id)
                            : schema.fromJson(jsonObj, id);

                    ResourceLocation sourceContext = resolveContextLocation(rawId, parsed);
                    def.setItemTexture(resolveRuneAsset(resourceManager, sourceContext, def.itemTexture()));
                    def.setRuneTooltipNameDecorator(resolveRuneAsset(resourceManager, sourceContext, def.runeTooltipNameDecorator()));
                    loaded.put(id, def);
                }
            } catch (Exception e) {
                FancyLogger.recordDatapackError("RUNE_PARSE", rawId.toString(),
                        "JSON parsing error: " + e.getMessage(), "Check JSON syntax and field types.");
            }
        }));

        replaceMapContents(runes, loaded);
        PublicScriptRegistry.replaceCategory("augment", runes.values());
        HackersAndSlashers.LOGGER.info("Loaded {} augment definitions from datapacks", runes.size());
    }

    public static String resolveSyncedAssetPath(ParsedHnsScript parsed, ResourceLocation fallbackId, String rawPath) {
        if (rawPath == null || rawPath.isBlank()) {
            return rawPath;
        }
        ResourceLocation contextLoc = resolveContextLocation(fallbackId, parsed);
        return FancyPathParser.parseString(rawPath, contextLoc);
    }

    private static ResourceLocation resolveContextLocation(ResourceLocation fallbackId, ParsedHnsScript parsed) {
        return FancyPathParser.parseSourceLocation(parsed != null ? parsed.sourceName() : null, fallbackId);
    }

    private static String resolveRuneAsset(ResourceManager resourceManager, ResourceLocation contextLoc, String rawPath) {
        if (rawPath == null || rawPath.isBlank()) {
            return rawPath;
        }
        return FancyPathParser.parse(rawPath, contextLoc, resourceManager).asString();
    }

    private static String normalizeAugmentPath(String path) {
        for (String prefix : AUGMENT_SUBDIR_PREFIXES) {
            if (path.startsWith(prefix)) {
                return path.substring(prefix.length());
            }
        }
        return path;
    }
}
