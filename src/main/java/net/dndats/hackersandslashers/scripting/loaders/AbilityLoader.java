package net.dndats.hackersandslashers.scripting.loaders;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.BasicAbility;
import net.dndats.hackersandslashers.scripting.script_classes.PassiveAbility;
import net.dndats.hackersandslashers.scripting.script_classes.UltimateAbility;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.io.InputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Reload listener responsible for discovering, compiling, and registering {@link Ability} definitions
 * ({@link PassiveAbility} and {@link BasicAbility}) from datapack {@code abilities/} directories.
 */
public class AbilityLoader extends HnsScriptReloadListener {

    private static final Map<String, Function<JsonObject, Ability>> ABILITY_FACTORIES = Map.of(
            "passive_ability", PassiveAbility::fromJson,
            "passive_abilities", PassiveAbility::fromJson,
            "passive", PassiveAbility::fromJson,
            "basic_ability", BasicAbility::fromJson,
            "basic_abilities", BasicAbility::fromJson,
            "ability", BasicAbility::fromJson,
            "ultimate", UltimateAbility::fromJson
    );

    public static final AbilityLoader INSTANCE = new AbilityLoader();

    public final Map<ResourceLocation, Ability> abilities = new ConcurrentHashMap<>();

    public AbilityLoader() {
        super("abilities", "ability", "passive_abilities", "basic_abilities");
        loadBuiltinFallbackAbilities(this.abilities);
    }

    /**
     * Preloads built-in base ability scripts from mod resources to guarantee availability prior to world load.
     */
    public void loadBuiltinFallbackAbilities() {
        loadBuiltinFallbackAbilities(this.abilities);
    }

    private void loadBuiltinFallbackAbilities(Map<ResourceLocation, Ability> target) {
        preloadBuiltinEntry("ignition_strike", "ignition_strike", target);
        preloadBuiltinEntry("double_strike", "double_strike", target);
        preloadBuiltinEntry("parry", "parry", target);
        preloadBuiltinEntry("jump_attack", "jump_attack", target);
    }

    private void preloadBuiltinEntry(String subPath, String idName, Map<ResourceLocation, Ability> target) {
        InputStream rawStream = getClass().getResourceAsStream("/data/hackersandslashers/abilities/" + subPath + ".hns");
        if (rawStream == null) {
            rawStream = getClass().getResourceAsStream("/data/hackersandslashers/abilities/" + subPath + ".json");
        }
        if (rawStream == null) {
            return;
        }
        try (InputStream stream = rawStream) {
            ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(stream, idName);
            if (parsed != null) {
                ResourceLocation fallbackId = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, idName);
                Ability ability = createAbility(parsed.rootObject(), parsed, fallbackId);
                if (ability != null && ability.getId() != null) {
                    target.put(ability.getId(), ability);
                }
            }
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Failed to preload built-in ability {}: {}", idName, e.getMessage());
        }
    }

    /**
     * Looks up a registered ability by its full {@link ResourceLocation} ID, or falls back to {@link UltimateLoader}.
     *
     * @param id The ability identifier.
     * @return The resolved {@link Ability}, or null if not registered.
     */
    public Ability getAbility(ResourceLocation id) {
        if (id == null) {
            return null;
        }
        Ability ability = this.abilities.get(id);
        return ability != null ? ability : UltimateLoader.INSTANCE.getUltimate(id);
    }

    /**
     * Looks up a registered ability by string name (auto-prefixing {@code hackersandslashers:} if omitted).
     *
     * @param nameOrId Raw ability ID or path.
     * @return The resolved {@link Ability}, or null if invalid or absent.
     */
    public Ability getAbility(String nameOrId) {
        if (nameOrId == null || nameOrId.isBlank()) {
            return null;
        }
        String normalized = nameOrId.contains(":") ? nameOrId : HackersAndSlashers.MODID + ":" + nameOrId;
        ResourceLocation id = ResourceLocation.tryParse(normalized);
        return id != null ? getAbility(id) : null;
    }

    /**
     * Checks whether an ability is registered under the specified ID.
     *
     * @param id The ability identifier.
     * @return {@code true} if present.
     */
    public boolean hasAbility(ResourceLocation id) {
        return id != null && (this.abilities.containsKey(id) || UltimateLoader.INSTANCE.hasUltimate(id));
    }

    /**
     * Returns an unmodifiable view of all loaded non-ultimate abilities.
     *
     * @return Map of ability IDs to instances.
     */
    public Map<ResourceLocation, Ability> getAllAbilities() {
        return Collections.unmodifiableMap(this.abilities);
    }

    /**
     * Registers or replaces an {@link Ability} instance in memory using its own ID.
     *
     * @param ability The ability to register.
     */
    public void registerAbility(Ability ability) {
        if (ability != null && ability.getId() != null) {
            this.abilities.put(ability.getId(), ability);
        }
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> map,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        Map<ResourceLocation, Ability> loaded = new HashMap<>();
        loadBuiltinFallbackAbilities(loaded);

        map.forEach((rawId, json) -> {
            try {
                if (!json.isJsonObject()) {
                    return;
                }
                JsonObject jsonObj = json.getAsJsonObject();
                String path = rawId.getPath();
                if (path.contains("/")) {
                    path = path.substring(path.lastIndexOf('/') + 1);
                }
                ResourceLocation cleanId = ResourceLocation.fromNamespaceAndPath(rawId.getNamespace(), path);

                ParsedHnsScript parsed = getParsedScript(rawId);
                if (parsed == null) {
                    parsed = getParsedScript(cleanId);
                }

                Ability ability = createAbility(jsonObj, parsed, cleanId);
                if (ability != null) {
                    if (ability.getId() == null) {
                        ability.setId(cleanId);
                    }
                    if (ability.getId() != null) {
                        loaded.put(ability.getId(), ability);
                    }
                }
            } catch (Exception e) {
                FancyLogger.recordDatapackError("ABILITY_PARSE", rawId.toString(), "Ability parsing error: " + e.getMessage(), "Check ability script syntax.");
            }
        });

        replaceMapContents(this.abilities, loaded);
        HackersAndSlashers.LOGGER.info("Loaded {} abilities from datapacks", this.abilities.size());
    }

    public static Ability createAbility(JsonObject jsonObj, ParsedHnsScript parsed, ResourceLocation fallbackId) {
        String rootType = resolveFactoryType(jsonObj, parsed);
        Function<JsonObject, Ability> factory = ABILITY_FACTORIES.get(rootType);
        if (factory == null) {
            throw new IllegalArgumentException("Unsupported ability type '" + rootType + "'.");
        }

        Ability ability = factory.apply(jsonObj);
        if (ability.getId() == null && fallbackId != null) {
            ability.setId(fallbackId);
        }
        if (parsed != null) {
            ability.populateFromParsedScript(parsed);
        }
        return ability;
    }

    private static String resolveFactoryType(JsonObject jsonObj, ParsedHnsScript parsed) {
        if (parsed != null && parsed.rootType() != null) {
            return parsed.rootType().toLowerCase();
        }
        if (jsonObj != null && jsonObj.has("abilityType") && jsonObj.get("abilityType").isJsonPrimitive()) {
            return jsonObj.get("abilityType").getAsString().trim().toLowerCase();
        }
        if (jsonObj != null && jsonObj.has("type") && jsonObj.get("type").isJsonPrimitive()) {
            return jsonObj.get("type").getAsString().trim().toLowerCase();
        }
        return "basic_ability";
    }
}

