package net.dndats.hackersandslashers.impl.manager;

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

public class StatOverrideLoader extends SimpleJsonResourceReloadListener {

    public static final Gson GSON = new GsonBuilder().create();
    public static final StatOverrideLoader INSTANCE = new StatOverrideLoader();

    public final Map<ResourceLocation, StatOverride> overrides = new HashMap<>();

    public StatOverrideLoader() {
        super(GSON, "stat_override");
    }

    public StatOverride getOverride(ResourceLocation id) {
        return overrides.get(id);
    }

    public boolean hasOverride(ResourceLocation id) {
        return overrides.containsKey(id);
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> resourceLocationJsonElementMap,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profilerFiller) {
        overrides.clear();
        resourceLocationJsonElementMap.forEach((id, json) -> {
            try {
                StatOverride override = GSON.fromJson(json, StatOverride.class);
                overrides.put(id, override);
            } catch (Exception e) {
                HackersAndSlashers.LOGGER.error("Failed to load stat override {}: {}", id, e.getMessage());
            }
        });
    }

}
