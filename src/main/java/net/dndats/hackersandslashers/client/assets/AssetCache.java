package net.dndats.hackersandslashers.client.assets;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side in-memory cache for dynamic audio (.ogg) and texture (.png) assets
 * received from server datapack synchronization.
 */
public class AssetCache {

    public static final AssetCache INSTANCE = new AssetCache();

    private final Map<ResourceLocation, byte[]> soundCache = new ConcurrentHashMap<>();
    private final Map<ResourceLocation, byte[]> textureCache = new ConcurrentHashMap<>();

    private AssetCache() {
    }

    /**
     * Replaces the local asset cache with synchronized server data.
     *
     * @param sounds   Map of sound identifiers to raw audio bytes.
     * @param textures Map of texture identifiers to raw image bytes.
     */
    public void populate(Map<ResourceLocation, byte[]> sounds, Map<ResourceLocation, byte[]> textures) {
        this.soundCache.clear();
        this.textureCache.clear();

        if (sounds != null) {
            this.soundCache.putAll(sounds);
        }
        if (textures != null) {
            this.textureCache.putAll(textures);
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

    /**
     * Resolves sound audio bytes by location identifier, supporting canonical IDs and relative paths.
     *
     * @param location The resource location to resolve.
     * @return Raw audio bytes or null if absent.
     */
    public byte[] getSound(ResourceLocation location) {
        if (location == null) return null;

        byte[] direct = this.soundCache.get(location);
        if (direct != null) return direct;

        String path = location.getPath();
        if (path.startsWith("sounds/") && path.endsWith(".ogg")) {
            String stripped = path.substring("sounds/".length(), path.length() - ".ogg".length());
            ResourceLocation canonical = ResourceLocation.fromNamespaceAndPath(location.getNamespace(), stripped);
            return this.soundCache.get(canonical);
        }

        return null;
    }

    /**
     * Resolves texture image bytes by location identifier, supporting canonical IDs and relative paths.
     *
     * @param location The resource location to resolve.
     * @return Raw image bytes or null if absent.
     */
    public byte[] getTexture(ResourceLocation location) {
        if (location == null) return null;

        byte[] direct = this.textureCache.get(location);
        if (direct != null) return direct;

        String path = location.getPath();
        if (path.startsWith("textures/") && path.endsWith(".png")) {
            String stripped = path.substring("textures/".length(), path.length() - ".png".length());
            ResourceLocation canonical = ResourceLocation.fromNamespaceAndPath(location.getNamespace(), stripped);
            return this.textureCache.get(canonical);
        }

        return null;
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
     * Retrieves all namespaces that declare at least one dynamic sound or texture.
     *
     * @return Set of unique namespace strings.
     */
    public Set<String> getNamespaces() {
        Set<String> namespaces = new HashSet<>();
        for (ResourceLocation loc : this.soundCache.keySet()) {
            namespaces.add(loc.getNamespace());
        }
        for (ResourceLocation loc : this.textureCache.keySet()) {
            namespaces.add(loc.getNamespace());
        }
        return namespaces;
    }

    /**
     * Synthesizes a virtual sounds.json payload for a given namespace,
     * registering all known sound assets under that namespace for OpenAL decoding.
     *
     * @param namespace Target resource namespace.
     * @return UTF-8 encoded byte array of the generated sounds.json, or null if namespace has no sounds.
     */
    public byte[] getSyntheticSoundsJson(String namespace) {
        if (namespace == null) return null;

        JsonObject root = new JsonObject();
        boolean hasSounds = false;

        for (ResourceLocation soundId : this.soundCache.keySet()) {
            if (soundId.getNamespace().equalsIgnoreCase(namespace)) {
                hasSounds = true;
                String soundName = soundId.getPath();
                if (soundName.startsWith("sounds/")) {
                    soundName = soundName.substring("sounds/".length());
                }
                if (soundName.endsWith(".ogg")) {
                    soundName = soundName.substring(0, soundName.length() - ".ogg".length());
                }

                JsonObject soundDef = new JsonObject();
                JsonArray soundList = new JsonArray();
                soundList.add(soundId.getNamespace() + ":sounds/" + soundName);
                soundDef.add("sounds", soundList);

                root.add(soundName, soundDef);
            }
        }

        if (!hasSounds) {
            return null;
        }

        return root.toString().getBytes(StandardCharsets.UTF_8);
    }

    public void clear() {
        this.soundCache.clear();
        this.textureCache.clear();
    }
}

