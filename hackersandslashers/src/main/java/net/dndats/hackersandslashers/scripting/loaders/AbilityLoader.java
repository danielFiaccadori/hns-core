package net.dndats.hackersandslashers.scripting.loaders;

import net.dndats.hnscript.scripting.loaders.HnsScriptReloadListener;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.enums.AbilityType;
import net.dndats.hnscript.scripting.execution.PublicScriptRegistry;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hnscript.utils.FancyLogger;
import net.dndats.hnscript.utils.helper.HnsSoundHelper;
import net.dndats.hnscript.utils.helper.ScriptIdHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.InputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Unified reload listener responsible for discovering, compiling, and registering all {@link Ability} definitions
 * ({@code PASSIVE}, {@code ACTIVE}, and {@code ULTIMATE}) from datapack {@code abilities/} and {@code ultimates/} directories.
 */
public class AbilityLoader extends HnsScriptReloadListener {

    public static final AbilityLoader INSTANCE = new AbilityLoader();

    public final Map<ResourceLocation, Ability> abilities = new ConcurrentHashMap<>();

    public AbilityLoader() {
        super("scripts/abilities", "ability", "scripts/ultimates");
        loadBuiltinFallbackAbilities(this.abilities);
        PublicScriptRegistry.replaceCategory("ability", this.abilities.values());
    }

    /**
     * Preloads built-in base ability scripts from mod resources to guarantee availability prior to world load.
     */
    public void loadBuiltinFallbackAbilities() {
        loadBuiltinFallbackAbilities(this.abilities);
        PublicScriptRegistry.replaceCategory("ability", this.abilities.values());
    }

    private void loadBuiltinFallbackAbilities(Map<ResourceLocation, Ability> target) {
        preloadBuiltinEntry("ignition_strike", "ignition_strike", target);
        preloadBuiltinEntry("double_strike", "double_strike", target);
        preloadBuiltinEntry("parry", "parry", target);
        preloadBuiltinEntry("jump_attack", "jump_attack", target);
        preloadBuiltinEntry("power_attack", "power_attack", target);
    }

    private void preloadBuiltinEntry(String subPath, String idName, Map<ResourceLocation, Ability> target) {
        InputStream rawStream = getClass().getResourceAsStream("/data/hackersandslashers/scripts/abilities/" + subPath + ".hns");
        if (rawStream == null) {
            rawStream = getClass().getResourceAsStream("/data/hackersandslashers/scripts/abilities/" + subPath + ".json");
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
     * Looks up a registered ability (passive, active, or ultimate) by its full {@link ResourceLocation} ID.
     *
     * @param id The ability identifier.
     * @return The resolved {@link Ability}, or {@code null} if not registered.
     */
    @Nullable
    public Ability getAbility(@Nullable ResourceLocation id) {
        if (id == null) {
            return null;
        }
        return this.abilities.get(id);
    }

    /**
     * Looks up a registered ability by string name (auto-prefixing {@code hackersandslashers:} if omitted).
     *
     * @param nameOrId Raw ability ID or path.
     * @return The resolved {@link Ability}, or {@code null} if invalid or absent.
     */
    @Nullable
    public Ability getAbility(@Nullable String nameOrId) {
        ResourceLocation id = ScriptIdHelper.resolveScriptId(nameOrId);
        return id != null ? getAbility(id) : null;
    }

    /**
     * Checks whether an ability is registered under the specified ID.
     *
     * @param id The ability identifier.
     * @return {@code true} if present.
     */
    public boolean hasAbility(@Nullable ResourceLocation id) {
        return id != null && this.abilities.containsKey(id);
    }

    /**
     * Returns an unmodifiable view of all loaded abilities across all {@link AbilityType} categories.
     *
     * @return Map of ability IDs to instances.
     */
    public Map<ResourceLocation, Ability> getAllAbilities() {
        return Collections.unmodifiableMap(this.abilities);
    }

    /**
     * Returns all loaded abilities matching the requested {@link AbilityType}.
     *
     * @param type Target ability classification.
     * @return Immutable list of matching abilities.
     */
    public List<Ability> getAbilitiesByType(@Nullable AbilityType type) {
        if (type == null) {
            return List.of();
        }
        return this.abilities.values().stream()
                .filter(ability -> ability.getType() == type)
                .toList();
    }

    /**
     * Registers or replaces an {@link Ability} instance in memory using its own ID.
     *
     * @param ability The ability to register.
     */
    public void registerAbility(@Nullable Ability ability) {
        if (ability != null && ability.getId() != null) {
            this.abilities.put(ability.getId(), ability);
            PublicScriptRegistry.replaceCategory("ability", this.abilities.values());
        }
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> map,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        Map<ResourceLocation, Ability> loaded = new HashMap<>();
        HnsSoundHelper.withResourceManager(resourceManager, () -> {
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
                    if (ability != null && ability.getId() != null) {
                        loaded.put(ability.getId(), ability);
                    }
                } catch (Exception e) {
                    FancyLogger.recordDatapackError("ABILITY_PARSE", rawId.toString(),
                            "Ability parsing error: " + e.getMessage(), "Check ability script syntax.");
                }
            });
        });

        replaceMapContents(this.abilities, loaded);
        PublicScriptRegistry.replaceCategory("ability", this.abilities.values());
        HackersAndSlashers.LOGGER.info("Loaded {} unified abilities from datapacks", this.abilities.size());
    }

    /**
     * Instantiates and populates a unified {@link Ability} from parsed JSON and optional {@link ParsedHnsScript}.
     *
     * @param jsonObj    Root JSON object.
     * @param parsed     Parsed HnScript AST (may be null for JSON scripts).
     * @param fallbackId Fallback identifier if omitted.
     * @return Populated {@link Ability}.
     */
    public static Ability createAbility(JsonObject jsonObj, @Nullable ParsedHnsScript parsed, @Nullable ResourceLocation fallbackId) {
        return HnsObjectSchema.of(Ability.class)
                .fromJson(jsonObj, parsed, fallbackId);
    }
}
