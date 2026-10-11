package net.dndats.hackersandslashers.datapacks.loaders;

import net.dndats.hackersandslashers.datapacks.models.*;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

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
                HackersAndSlashers.LOGGER.error("Failed to load stat override {}: {}", id, e.getMessage());
            }
        });

        overrides.clear();
        overrides.putAll(newOverrides);
        net.dndats.hackersandslashers.utils.helper.ItemHelper.clearPresetCache();
    }

}
