package net.dndats.hackersandslashers.datapacks;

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

public class MobBehaviorOverrideLoader extends SimpleJsonResourceReloadListener {

    public static final Gson GSON = new GsonBuilder().create();
    public static final MobBehaviorOverrideLoader INSTANCE = new MobBehaviorOverrideLoader();

    public final Map<ResourceLocation, MobModifiersOverride> overrides = new HashMap<>();

    public MobBehaviorOverrideLoader() {
        super(GSON, "mob_behavior_override");
    }

    public MobModifiersOverride getOverride(ResourceLocation id) {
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
                MobModifiersOverride override = GSON.fromJson(json, MobModifiersOverride.class);
                overrides.put(id, override);
            } catch (Exception e) {
                HackersAndSlashers.LOGGER.error("Failed to load mob behavior override {}: {}", id, e.getMessage());
            }
        });
    }

}
