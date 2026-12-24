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

public class AbilityLoader extends HnsScriptReloadListener {

    public static final AbilityLoader INSTANCE = new AbilityLoader();

    public final Map<ResourceLocation, Ability> abilities = new ConcurrentHashMap<>();

    public AbilityLoader() {
        super("scripts/abilities", "ability");
        loadBuiltinFallbackAbilities(this.abilities);
        PublicScriptRegistry.replaceCategory("ability", this.abilities.values());
    }

    public void loadBuiltinFallbackAbilities() {
        loadBuiltinFallbackAbilities(this.abilities);
        PublicScriptRegistry.replaceCategory("ability", this.abilities.values());
    }

    private void loadBuiltinFallbackAbilities(Map<ResourceLocation, Ability> target) {
        preloadBuiltinEntry("ignition_strike", "ignition_strike", target);
        preloadBuiltinEntry("double_strike", "double_strike", target);
        preloadBuiltinEntry("parry", "parry", target);
        preloadBuiltinEntry("bash", "bash", target);
        preloadBuiltinEntry("jump_attack", "jump_attack", target);
        preloadBuiltinEntry("power_attack", "power_attack", target);
    }

    private void preloadBuiltinEntry(String subPath, String idName, Map<ResourceLocation, Ability> target) {
        InputStream rawStream = getClass().getResourceAsStream("/data/hackersandslashers/scripts/abilities/" + subPath + ".hns");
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

    @Nullable
    public Ability getAbility(@Nullable ResourceLocation id) {
        if (id == null) {
            return null;
        }
        return this.abilities.get(id);
    }

    @Nullable
    public Ability getAbility(@Nullable String nameOrId) {
        ResourceLocation id = ScriptIdHelper.resolveScriptId(nameOrId);
        return id != null ? getAbility(id) : null;
    }

    public boolean hasAbility(@Nullable ResourceLocation id) {
        return id != null && this.abilities.containsKey(id);
    }

    public Map<ResourceLocation, Ability> getAllAbilities() {
        return Collections.unmodifiableMap(this.abilities);
    }

    public List<Ability> getAbilitiesByType(@Nullable AbilityType type) {
        if (type == null) {
            return List.of();
        }
        return this.abilities.values().stream()
                .filter(ability -> ability.getType() == type)
                .toList();
    }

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

    public static Ability createAbility(JsonObject jsonObj, @Nullable ParsedHnsScript parsed, @Nullable ResourceLocation fallbackId) {
        return HnsObjectSchema.of(Ability.class)
                .fromJson(jsonObj, parsed, fallbackId);
    }
}
