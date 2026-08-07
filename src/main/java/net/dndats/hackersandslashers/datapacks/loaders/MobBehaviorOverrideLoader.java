package net.dndats.hackersandslashers.datapacks.loaders;

import net.dndats.hackersandslashers.datapacks.models.*;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.utils.FancyLogger;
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
    private final Map<ResourceLocation, MobModifiersOverride> finalOverrides = new HashMap<>();

    public MobBehaviorOverrideLoader() {
        super(GSON, "mob_behavior_override");
    }

    public MobModifiersOverride getOverride(ResourceLocation id) {
        return finalOverrides.get(id);
    }

    public boolean hasOverride(ResourceLocation id) {
        return finalOverrides.containsKey(id);
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> resourceLocationJsonElementMap,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profilerFiller) {
        Map<ResourceLocation, MobModifiersOverride> candidates = new HashMap<>();
        resourceLocationJsonElementMap.forEach((fileId, json) -> {
            try {
                MobModifiersOverride newOverride = MobModifiersOverride.fromJson(json.getAsJsonObject());

                // LOG
                HackersAndSlashers.LOGGER.info("Override carregado com prioridade {}", newOverride.priority);
                // LOG

                MobModifiersOverride existingCandidate = candidates.get(fileId);

                if (existingCandidate == null || newOverride.priority < existingCandidate.priority) {
                    candidates.put(fileId, newOverride);
                }

            } catch (Exception e) {
                FancyLogger.log(e);
            }
        });


        this.finalOverrides.clear();
        this.finalOverrides.putAll(candidates);

        HackersAndSlashers.LOGGER.info("Loaded {} prioritized mob behavior overrides.", this.finalOverrides.size());
    }
}