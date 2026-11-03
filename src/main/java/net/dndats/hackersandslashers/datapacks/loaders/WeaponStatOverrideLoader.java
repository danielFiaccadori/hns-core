package net.dndats.hackersandslashers.datapacks.loaders;

import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;


public class WeaponStatOverrideLoader extends HnsScriptReloadListener {

    public static final WeaponStatOverrideLoader INSTANCE = new WeaponStatOverrideLoader();

    public final Map<ResourceLocation, WeaponStatOverride> overrides = new ConcurrentHashMap<>();

    public WeaponStatOverrideLoader() {
        super("presets");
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
                FancyLogger.recordDatapackError("PRESET_PARSE", id.toString(), "Script parsing error: " + e.getMessage(), "Check preset script syntax and field types.");
            }
        });

        overrides.clear();
        overrides.putAll(newOverrides);
        ItemHelper.clearPresetCache();
    }
}
