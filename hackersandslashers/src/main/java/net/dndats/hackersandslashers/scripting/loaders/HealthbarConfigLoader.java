package net.dndats.hackersandslashers.scripting.loaders;

import net.dndats.hnscript.scripting.loaders.HnsScriptReloadListener;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class HealthbarConfigLoader extends SimpleJsonResourceReloadListener {

    public static final Gson GSON = new GsonBuilder().create();
    public static final HealthbarConfigLoader INSTANCE = new HealthbarConfigLoader();

    private final Map<ResourceLocation, ResourceLocation> effectIcons = new ConcurrentHashMap<>();
    private final Map<ResourceLocation, ResourceLocation> featureIcons = new ConcurrentHashMap<>();

    public HealthbarConfigLoader() {
        super(GSON, "healthbar");
    }

    public ResourceLocation getEffectIcon(ResourceLocation effectId) {
        return effectIcons.get(effectId);
    }

    public ResourceLocation getFeatureIcon(ResourceLocation featureId) {
        return featureIcons.get(featureId);
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> resourceList,
                         @NotNull ResourceManager resourceManager,
                         @NotNull ProfilerFiller profiler) {

        Map<ResourceLocation, ResourceLocation> newEffects = new HashMap<>();
        Map<ResourceLocation, ResourceLocation> newFeatures = new HashMap<>();

        resourceList.forEach((fileId, json) -> {
            try {
                JsonObject jsonObject = json.getAsJsonObject();
                String fileName = fileId.getPath();

                if (fileName.equals("healthbar_effects")) {
                    jsonObject.entrySet().forEach(entry -> {
                        ResourceLocation effectId = ResourceLocation.parse(entry.getKey());
                        ResourceLocation texturePath = formatTextureLocation(entry.getValue().getAsString());
                        newEffects.put(effectId, texturePath);
                    });
                }
                else if (fileName.equals("healthbar_features")) {
                    jsonObject.entrySet().forEach(entry -> {
                        ResourceLocation featureId = ResourceLocation.parse(entry.getKey());
                        ResourceLocation texturePath = formatTextureLocation(entry.getValue().getAsString());
                        newFeatures.put(featureId, texturePath);
                    });
                }

            } catch (Exception e) {
                HackersAndSlashers.LOGGER.error("Error while trying to load healthbar JSON: {}", fileId, e);
            }
        });

        HnsScriptReloadListener.replaceMapContents(this.effectIcons, newEffects);
        HnsScriptReloadListener.replaceMapContents(this.featureIcons, newFeatures);

        HackersAndSlashers.LOGGER.info("Loaded {} healthbar assets, and {} healthbar features.", effectIcons.size(), featureIcons.size());
    }

    private ResourceLocation formatTextureLocation(String path) {
        if (path.contains(":")) {
            return ResourceLocation.parse(path);
        }
        return ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/vfx/icons/" + path);
    }
}