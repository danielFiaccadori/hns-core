package net.dndats.hackersandslashers.datapacks.loaders;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reload listener responsible for loading and caching weapon stat presets and overrides from datapacks.
 */
public class WeaponStatOverrideLoader extends SimpleJsonResourceReloadListener {

    public static final Gson GSON = new GsonBuilder().create();
    public static final WeaponStatOverrideLoader INSTANCE = new WeaponStatOverrideLoader();

    public final Map<ResourceLocation, WeaponStatOverride> overrides = new ConcurrentHashMap<>();

    public WeaponStatOverrideLoader() {
        super(GSON, "presets");
    }

    public WeaponStatOverride getOverride(ResourceLocation id) {
        return overrides.get(id);
    }

    public boolean hasOverride(ResourceLocation id) {
        return overrides.containsKey(id);
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> map,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {
        Map<ResourceLocation, WeaponStatOverride> newOverrides = new HashMap<>();

        map.forEach((id, json) -> {
            try {
                WeaponStatOverride override = WeaponStatOverride.fromJson(json.getAsJsonObject());
                newOverrides.put(id, override);
            } catch (Exception e) {
                FancyLogger.recordDatapackError("PRESET_PARSE", id.toString(), "JSON parsing error: " + e.getMessage(), "Check JSON syntax and field types.");
            }
        });

        overrides.clear();
        overrides.putAll(newOverrides);
        ItemHelper.clearPresetCache();
    }
}
