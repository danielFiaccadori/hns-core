package net.dndats.hackersandslashers.scripting.loaders;

import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.script_classes.WorldVfxDefinition;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reload listener responsible for loading reusable world-spawned VFX definitions ({@code world_vfx})
 * from {@code .hns} scripts or {@code .json} files.
 * Scans {@code world_vfx/}, {@code scripts/world_vfx/}, {@code vfx/world/}, and {@code scripting/world_vfx/}.
 */
public class WorldVfxLoader extends HnsScriptReloadListener {

    public static final WorldVfxLoader INSTANCE = new WorldVfxLoader();

    public final Map<ResourceLocation, WorldVfxDefinition> worldVfx = new ConcurrentHashMap<>();

    public WorldVfxLoader() {
        super("world_vfx", "world_vfx", "scripts/world_vfx", "vfx/world", "scripting/world_vfx");
    }

    /**
     * Looks up a loaded {@link WorldVfxDefinition} by resource identifier.
     *
     * @param id Resource identifier.
     * @return Definition instance, or {@code null} if not loaded.
     */
    @Nullable
    public WorldVfxDefinition getWorldVfx(ResourceLocation id) {
        if (id == null) return null;
        return worldVfx.get(id);
    }

    /**
     * Looks up a loaded {@link WorldVfxDefinition} by string identifier, defaulting namespace to {@code hackersandslashers}.
     *
     * @param idString Raw identifier string.
     * @return Definition instance, or {@code null} if invalid or absent.
     */
    @Nullable
    public static WorldVfxDefinition resolve(String idString) {
        if (idString == null || idString.isBlank()) {
            return null;
        }
        ResourceLocation id = idString.contains(":")
                ? ResourceLocation.tryParse(idString)
                : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, idString);
        return id != null ? INSTANCE.worldVfx.get(id) : null;
    }

    /**
     * Checks whether a {@code world_vfx} definition is registered under {@code id}.
     *
     * @param id Resource identifier.
     * @return {@code true} if present.
     */
    public boolean hasWorldVfx(ResourceLocation id) {
        return id != null && worldVfx.containsKey(id);
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> map,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        Map<ResourceLocation, WorldVfxDefinition> loaded = new HashMap<>();

        map.forEach((id, json) -> {
            try {
                if (json.isJsonObject()) {
                    WorldVfxDefinition def = WorldVfxDefinition.fromJson(id, json.getAsJsonObject());
                    def.setId(id);
                    def.populateFromParsedScript(getParsedScript(id));
                    loaded.put(id, def);
                }
            } catch (Exception e) {
                FancyLogger.recordDatapackError("WORLD_VFX_PARSE", id.toString(),
                        "World VFX parsing error: " + e.getMessage(), "Check world_vfx syntax and field types.");
            }
        });

        replaceMapContents(worldVfx, loaded);
        HackersAndSlashers.LOGGER.info("Loaded {} world_vfx definitions from datapacks", worldVfx.size());
    }
}

