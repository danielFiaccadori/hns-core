package net.dndats.hackersandslashers.client.utils;

import com.mojang.blaze3d.platform.NativeImage;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.utils.helper.ResourceHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;

import java.io.ByteArrayInputStream;
import java.util.Base64;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side manager responsible for loading, decoding, caching, and uploading dynamic OpenGL
 * textures originating from Base64 payloads or datapack raw bytes into GPU VRAM.
 */
public class DynamicTextureManager {

    private static final Map<String, ResourceLocation> CACHE = new ConcurrentHashMap<>();
    private static final Set<ResourceLocation> REGISTERED_TEXTURES = ConcurrentHashMap.newKeySet();

    /**
     * Resolves a texture string (Base64 payload or ResourceLocation string) to a valid ResourceLocation.
     * If the input is Base64, creates and uploads a DynamicTexture to the GPU if not already cached.
     *
     * @param identifier Unique identifier key for this texture (e.g. "rune_flourish_fire").
     * @param rawSource  The raw texture source (Base64 data or standard resource location).
     * @return Resolved ResourceLocation or null if invalid.
     */
    public static ResourceLocation resolveOrRegister(String identifier, String rawSource) {
        if (rawSource == null || rawSource.isBlank()) {
            return null;
        }

        String trimmed = rawSource.trim();

        // 1. If it's a Base64 image payload
        if (ResourceHelper.isBase64Image(trimmed)) {
            return registerFromBase64(identifier, trimmed);
        }

        // 2. If it's already a registered dynamic texture identifier
        ResourceLocation cached = CACHE.get(identifier);
        if (cached != null) {
            return cached;
        }

        // 3. Resolve path and check if byte payload can be dynamically registered
        ResourceLocation parsedLoc = ResourceHelper.resolvePath(null, trimmed);
        if (parsedLoc != null) {
            byte[] bytes = ResourceHelper.readBytes(Minecraft.getInstance().getResourceManager(), parsedLoc);
            if (bytes != null && bytes.length > 0) {
                return registerFromBytes(identifier, bytes);
            }
            return parsedLoc;
        }

        return ResourceLocation.tryParse(trimmed);
    }

    /**
     * Decodes Base64 data and registers it as a dynamic OpenGL texture.
     *
     * @param identifier Unique identifier for the texture.
     * @param base64     The Base64 encoded PNG data.
     * @return The registered ResourceLocation, or null on failure.
     */
    public static ResourceLocation registerFromBase64(String identifier, String base64) {
        if (identifier == null || base64 == null || base64.isBlank()) {
            return null;
        }

        ResourceLocation cached = CACHE.get(identifier);
        if (cached != null) {
            return cached;
        }

        try {
            String cleaned = ResourceHelper.cleanBase64(base64);
            byte[] bytes = Base64.getDecoder().decode(cleaned);
            return registerFromBytes(identifier, bytes);
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Failed to decode Base64 dynamic texture for '{}': {}", identifier, e.getMessage());
            return null;
        }
    }

    /**
     * Reads image bytes and registers them as a dynamic OpenGL texture with the TextureManager.
     *
     * @param identifier Unique identifier for the texture.
     * @param bytes      Raw PNG image bytes.
     * @return The registered ResourceLocation, or null on failure.
     */
    public static ResourceLocation registerFromBytes(String identifier, byte[] bytes) {
        if (identifier == null || bytes == null || bytes.length == 0) {
            return null;
        }

        ResourceLocation cached = CACHE.get(identifier);
        if (cached != null) {
            return cached;
        }

        try {
            NativeImage image = NativeImage.read(new ByteArrayInputStream(bytes));
            return registerFromNativeImage(identifier, image);
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Failed to read image bytes for dynamic texture '{}': {}", identifier, e.getMessage());
            return null;
        }
    }

    /**
     * Registers a pre-built NativeImage as a dynamic OpenGL texture in GPU VRAM.
     *
     * @param identifier Unique identifier for the texture.
     * @param image      The NativeImage instance to upload.
     * @return The registered ResourceLocation, or null on failure.
     */
    public static ResourceLocation registerFromNativeImage(String identifier, NativeImage image) {
        if (identifier == null || image == null) {
            return null;
        }

        ResourceLocation cached = CACHE.get(identifier);
        if (cached != null) {
            return cached;
        }

        try {
            DynamicTexture texture = new DynamicTexture(image);
            TextureManager textureManager = Minecraft.getInstance().getTextureManager();

            String sanitized = identifier.toLowerCase().replaceAll("[^a-z0-9/._-]", "_");
            ResourceLocation location = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "dynamic/" + sanitized);

            textureManager.register(location, texture);
            CACHE.put(identifier, location);
            REGISTERED_TEXTURES.add(location);

            return location;
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Failed to register dynamic texture for '{}': {}", identifier, e.getMessage());
            return null;
        }
    }

    /**
     * Checks if a dynamic texture with the given identifier is already loaded in cache.
     *
     * @param identifier Unique identifier key.
     * @return True if loaded, false otherwise.
     */
    public static boolean isRegistered(String identifier) {
        return CACHE.containsKey(identifier);
    }

    /**
     * Retrieves the cached ResourceLocation for the identifier if present.
     *
     * @param identifier Unique identifier key.
     * @return Cached ResourceLocation or null.
     */
    public static ResourceLocation getCached(String identifier) {
        return CACHE.get(identifier);
    }

    /**
     * Releases all registered dynamic textures from GPU VRAM and clears memory caches.
     * Typically invoked during client resource reload.
     */
    public static void clearCache() {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.getTextureManager() != null) {
            for (ResourceLocation location : REGISTERED_TEXTURES) {
                try {
                    mc.getTextureManager().release(location);
                } catch (Exception ignored) {
                }
            }
        }
        REGISTERED_TEXTURES.clear();
        CACHE.clear();
    }
}
