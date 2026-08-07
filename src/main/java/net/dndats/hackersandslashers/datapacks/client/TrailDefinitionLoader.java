package net.dndats.hackersandslashers.datapacks.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.datapacks.models.TrailDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class TrailDefinitionLoader extends SimpleJsonResourceReloadListener {

    private static final Gson GSON = new GsonBuilder().create();
    public static final TrailDefinitionLoader INSTANCE = new TrailDefinitionLoader();
    
    private final Map<ResourceLocation, TrailDefinition> trailDefinitions = new ConcurrentHashMap<>();

    public TrailDefinitionLoader() {
        super(GSON, "trails");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> pObject, ResourceManager pResourceManager, ProfilerFiller pProfiler) {
        trailDefinitions.clear();

        pObject.forEach((resourceLocation, jsonElement) -> {
            try {
                JsonObject jsonObject = jsonElement.getAsJsonObject();
                TrailDefinition definition = TrailDefinition.fromJson(jsonObject);
                trailDefinitions.put(resourceLocation, definition);
            } catch (Exception e) {
                HackersAndSlashers.LOGGER.error("Failed to parse trail definition: " + resourceLocation, e);
            }
        });

        HackersAndSlashers.LOGGER.info("Loaded " + trailDefinitions.size() + " trail definitions.");
    }
    
    public TrailDefinition getTrailDefinition(ResourceLocation id) {
        return trailDefinitions.get(id);
    }
    
    public Map<ResourceLocation, TrailDefinition> getAllTrails() {
        return trailDefinitions;
    }
}
