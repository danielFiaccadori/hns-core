package net.dndats.hnscript.client.assets;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.dndats.hnscript.utils.helper.ResourceHelper;
import net.minecraft.resources.ResourceLocation;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side in-memory cache for dynamic audio (.ogg), texture (.png), and Bedrock model/animation assets
 * received from server datapack synchronization.
 */
public class AssetCache {

    public static final AssetCache INSTANCE = new AssetCache();

    private final Map<ResourceLocation, byte[]> soundCache = new ConcurrentHashMap<>();
    private final Map<ResourceLocation, byte[]> textureCache = new ConcurrentHashMap<>();
    private final Map<ResourceLocation, byte[]> modelCache = new ConcurrentHashMap<>();

    private AssetCache() {
    }

    /**
     * Replaces the local asset cache with synchronized server data.
     */
    public void populate(Map<ResourceLocation, byte[]> sounds, Map<ResourceLocation, byte[]> textures) {
        populate(sounds, textures, Map.of());
    }

    /**
     * Replaces the local asset cache with synchronized server sound, texture, and Bedrock model/animation data.
     */
    public void populate(Map<ResourceLocation, byte[]> sounds,
                         Map<ResourceLocation, byte[]> textures,
                         Map<ResourceLocation, byte[]> models) {
        this.soundCache.clear();
        this.textureCache.clear();
        this.modelCache.clear();

        if (sounds != null) {
            this.soundCache.putAll(sounds);
        }
        if (textures != null) {
            this.textureCache.putAll(textures);
        }
        if (models != null) {
            this.modelCache.putAll(models);
        }
    }

    public void putSound(ResourceLocation id, byte[] bytes) {
        if (id != null && bytes != null) {
            this.soundCache.put(id, bytes);
        }
    }

    public void putTexture(ResourceLocation id, byte[] bytes) {
        if (id != null && bytes != null) {
            this.textureCache.put(id, bytes);
        }
    }

    public void putModel(ResourceLocation id, byte[] bytes) {
        if (id != null && bytes != null) {
            this.modelCache.put(id, bytes);
        }
    }

    /**
     * Resolves sound audio bytes by location identifier, supporting canonical IDs and relative paths.
     */
    public byte[] getSound(ResourceLocation location) {
        return ResourceHelper.lookupAssetBytes(this.soundCache, location, "sounds/", ".ogg");
    }

    /**
     * Resolves texture image bytes by location identifier, supporting canonical IDs and relative paths.
     */
    public byte[] getTexture(ResourceLocation location) {
        return ResourceHelper.lookupAssetBytes(this.textureCache, location, "textures/", ".png");
    }

    /**
     * Resolves synchronized dynamic bytes for sounds, Bedrock models/animations, or textures
     * according to the requested location's extension.
     */
    public byte[] resolveBytes(ResourceLocation location) {
        if (location == null) {
            return null;
        }
        String path = location.getPath();
        if (path.endsWith(".ogg")) {
            return getSound(location);
        }
        if (path.endsWith(".geo.json") || path.endsWith(".animation.json")) {
            return getModelData(location, "");
        }
        return getTexture(location);
    }

    public boolean hasSound(ResourceLocation location) {
        return getSound(location) != null;
    }

    public boolean hasTexture(ResourceLocation location) {
        return getTexture(location) != null;
    }

    public Map<ResourceLocation, byte[]> getAllSounds() {
        return Collections.unmodifiableMap(this.soundCache);
    }

    public Map<ResourceLocation, byte[]> getAllTextures() {
        return Collections.unmodifiableMap(this.textureCache);
    }

    /**
     * Resolves Bedrock model or animation JSON bytes by location identifier,
     * checking canonical paths, relative filenames, and optional extension suffixes.
     */
    public byte[] getModelData(ResourceLocation location, String defaultExtension) {
        if (location == null) {
            return null;
        }
        byte[] direct = ResourceHelper.lookupAssetBytes(this.modelCache, location, "", "");
        if (direct != null) {
            return direct;
        }
        if (defaultExtension != null && !defaultExtension.isEmpty() && !location.getPath().endsWith(defaultExtension)) {
            ResourceLocation withExt = ResourceLocation.fromNamespaceAndPath(
                    location.getNamespace(), location.getPath() + defaultExtension);
            return ResourceHelper.lookupAssetBytes(this.modelCache, withExt, "", "");
        }
        return null;
    }

    public Map<ResourceLocation, byte[]> getAllModels() {
        return Collections.unmodifiableMap(this.modelCache);
    }

    /**
     * Retrieves all namespaces that declare at least one dynamic sound, texture, or model asset.
     */
    public Set<String> getNamespaces() {
        Set<String> namespaces = new HashSet<>();
        for (ResourceLocation loc : this.soundCache.keySet()) {
            namespaces.add(loc.getNamespace());
        }
        for (ResourceLocation loc : this.textureCache.keySet()) {
            namespaces.add(loc.getNamespace());
        }
        for (ResourceLocation loc : this.modelCache.keySet()) {
            namespaces.add(loc.getNamespace());
        }
        return namespaces;
    }

    /**
     * Synthesizes a virtual sounds.json payload for a given namespace,
     * registering all known sound assets under that namespace for OpenAL decoding.
     */
    public byte[] getSyntheticSoundsJson(String namespace) {
        if (namespace == null) return null;

        JsonObject root = new JsonObject();
        boolean hasSounds = false;

        for (ResourceLocation soundId : this.soundCache.keySet()) {
            if (soundId.getNamespace().equalsIgnoreCase(namespace)) {
                hasSounds = true;
                String soundName = ResourceHelper.normalizeAssetPath(soundId.getPath(), ".ogg", "sounds/");
                JsonObject soundDef = createSoundDefinition(soundId.getNamespace(), soundName);
                root.add(soundName, soundDef);

                String simpleName = ResourceHelper.extractSimpleAssetName(soundName);
                if (!simpleName.equals(soundName) && !root.has(simpleName)) {
                    root.add(simpleName, createSoundDefinition(soundId.getNamespace(), soundName));
                }
            }
        }

        if (!hasSounds) {
            return null;
        }

        return root.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static JsonObject createSoundDefinition(String namespace, String canonicalSoundName) {
        JsonObject soundDef = new JsonObject();
        JsonArray soundList = new JsonArray();
        soundList.add(namespace + ":sounds/" + canonicalSoundName);
        soundDef.add("sounds", soundList);
        return soundDef;
    }

    public void clear() {
        this.soundCache.clear();
        this.textureCache.clear();
        this.modelCache.clear();
    }
}
