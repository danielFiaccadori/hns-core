package net.dndats.hackersandslashers.datapacks.loaders;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.datapacks.models.PoseDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

public class PoseDefinitionLoader extends SimpleJsonResourceReloadListener {

    public static final Gson GSON = new GsonBuilder().create();
    public static final PoseDefinitionLoader INSTANCE = new PoseDefinitionLoader();

    public final Map<ResourceLocation, PoseDefinition> poses = new HashMap<>();

    public PoseDefinitionLoader() {
        super(GSON, "poses");
    }

    public PoseDefinition getPose(ResourceLocation id) {
        return poses.get(id);
    }

    public boolean hasPose(ResourceLocation id) {
        return poses.containsKey(id);
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> map,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {

        poses.clear();

        map.forEach((id, json) -> {
            try {
                PoseDefinition pose = PoseDefinition.fromJson(json.getAsJsonObject());
                poses.put(id, pose);
            } catch (Exception e) {
                HackersAndSlashers.LOGGER.error("Failed to load pose definition {}: {}", id, e.getMessage());
            }
        });
    }

}
