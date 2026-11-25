package net.dndats.hnscript.client.utils;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.utils.helper.ResourceHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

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

    /**
     * Metadata record describing a registered dynamic GPU texture and its native dimensions.
     *
     * @param location Registered GPU texture resource location.
     * @param width    Native image width in pixels.
     * @param height   Native image height in pixels.
     */
    public record DynamicIconTexture(ResourceLocation location, int width, int height) {}

    private static final Map<String, ResourceLocation> CACHE = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, DynamicIconTexture> LOCATION_METADATA = new ConcurrentHashMap<>();
    private static final Set<ResourceLocation> REGISTERED_TEXTURES = ConcurrentHashMap.newKeySet();

    /**
     * Resolves a texture string (Base64 payload or ResourceLocation string) to a valid ResourceLocation
     * with gradual mipmap minification enabled for UI rendering.
     */
    public static ResourceLocation resolveOrRegister(String identifier, String rawSource) {
        return resolveOrRegister(identifier, rawSource, true);
    }

    /**
     * Resolves a texture string (Base64 payload or ResourceLocation string) to a valid ResourceLocation.
     */
    public static ResourceLocation resolveOrRegister(String identifier, String rawSource, boolean smoothMinification) {
        if (rawSource == null || rawSource.isBlank()) {
            return null;
        }

        String trimmed = rawSource.trim();

        if (ResourceHelper.isBase64Image(trimmed)) {
            return registerFromBase64(identifier, trimmed, smoothMinification);
        }

        ResourceLocation cached = CACHE.get(identifier);
        if (cached != null) {
            return cached;
        }

        ResourceLocation parsedLoc = ResourceHelper.resolvePath(null, trimmed);
        if (parsedLoc != null) {
            byte[] bytes = ResourceHelper.readBytes(Minecraft.getInstance().getResourceManager(), parsedLoc);
            if (bytes != null && bytes.length > 0) {
                return registerFromBytes(identifier, bytes, smoothMinification);
            }
            return parsedLoc;
        }

        return ResourceLocation.tryParse(trimmed);
    }

    /**
     * Resolves a static asset {@link ResourceLocation} into a cached {@link DynamicIconTexture}
     * with optional gradual mipmap minification.
     */
    public static DynamicIconTexture resolveStaticResourceIcon(ResourceLocation sourceLocation, boolean smoothMinification) {
        if (sourceLocation == null) {
            return null;
        }

        DynamicIconTexture existing = LOCATION_METADATA.get(sourceLocation);
        if (existing != null) {
            return existing;
        }

        String identifier = "static_ui_icon_" + sourceLocation;
        ResourceLocation cachedLoc = CACHE.get(identifier);
        if (cachedLoc != null) {
            return LOCATION_METADATA.get(cachedLoc);
        }

        byte[] bytes = ResourceHelper.readBytes(Minecraft.getInstance().getResourceManager(), sourceLocation);
        if (bytes == null || bytes.length == 0) {
            return null;
        }

        ResourceLocation registered = registerFromBytes(identifier, bytes, smoothMinification);
        return registered != null ? LOCATION_METADATA.get(registered) : null;
    }

    /**
     * Retrieves cached dimension metadata for a registered dynamic texture location.
     */
    public static DynamicIconTexture getMetadataByLocation(ResourceLocation location) {
        return location != null ? LOCATION_METADATA.get(location) : null;
    }

    /**
     * Decodes Base64 data and registers it as a dynamic OpenGL texture.
     */
    public static ResourceLocation registerFromBase64(String identifier, String base64) {
        return registerFromBase64(identifier, base64, false);
    }

    /**
     * Decodes Base64 data and registers it as a dynamic OpenGL texture with configurable minification.
     */
    public static ResourceLocation registerFromBase64(String identifier, String base64, boolean smoothMinification) {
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
            return registerFromBytes(identifier, bytes, smoothMinification);
        } catch (Exception e) {
            HnScriptMod.LOGGER.error("Failed to decode Base64 dynamic texture for '{}': {}", identifier, e.getMessage());
            return null;
        }
    }

    /**
     * Reads image bytes and registers them as a dynamic OpenGL texture with the TextureManager.
     */
    public static ResourceLocation registerFromBytes(String identifier, byte[] bytes) {
        return registerFromBytes(identifier, bytes, false);
    }

    /**
     * Reads image bytes and registers them as a dynamic OpenGL texture with configurable minification.
     */
    public static ResourceLocation registerFromBytes(String identifier, byte[] bytes, boolean smoothMinification) {
        if (identifier == null || bytes == null || bytes.length == 0) {
            return null;
        }

        ResourceLocation cached = CACHE.get(identifier);
        if (cached != null) {
            return cached;
        }

        try {
            NativeImage image = NativeImage.read(new ByteArrayInputStream(bytes));
            return registerFromNativeImage(identifier, image, smoothMinification);
        } catch (Exception e) {
            HnScriptMod.LOGGER.error("Failed to read image bytes for dynamic texture '{}': {}", identifier, e.getMessage());
            return null;
        }
    }

    /**
     * Registers a pre-built NativeImage as a dynamic OpenGL texture in GPU VRAM.
     */
    public static ResourceLocation registerFromNativeImage(String identifier, NativeImage image) {
        return registerFromNativeImage(identifier, image, false);
    }

    /**
     * Registers a pre-built NativeImage as a dynamic OpenGL texture in GPU VRAM,
     * optionally configuring continuous trilinear mipmap minification with crisp nearest magnification.
     */
    public static ResourceLocation registerFromNativeImage(String identifier, NativeImage image, boolean smoothMinification) {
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
            ResourceLocation location = ResourceLocation.fromNamespaceAndPath(HnScriptMod.MODID, "dynamic/" + sanitized);

            textureManager.register(location, texture);
            if (smoothMinification) {
                if (RenderSystem.isOnRenderThread()) {
                    applySmoothMinificationMipmaps(texture, image);
                } else {
                    RenderSystem.recordRenderCall(() -> applySmoothMinificationMipmaps(texture, image));
                }
            }
            CACHE.put(identifier, location);
            LOCATION_METADATA.put(location, new DynamicIconTexture(location, image.getWidth(), image.getHeight()));
            REGISTERED_TEXTURES.add(location);

            return location;
        } catch (Exception e) {
            HnScriptMod.LOGGER.error("Failed to register dynamic texture for '{}': {}", identifier, e.getMessage());
            return null;
        }
    }

    private static void applySmoothMinificationMipmaps(DynamicTexture texture, NativeImage baseImage) {
        int width = baseImage.getWidth();
        int height = baseImage.getHeight();
        int maxDim = Math.max(width, height);
        int maxLevel = 0;
        while ((maxDim >> maxLevel) > 1) {
            maxLevel++;
        }

        TextureUtil.prepareImage(NativeImage.InternalGlFormat.RGBA, texture.getId(), maxLevel, width, height);
        texture.bind();
        baseImage.upload(0, 0, 0, 0, 0, width, height, false, true, true, false);

        NativeImage current = baseImage;
        try {
            for (int level = 1; level <= maxLevel; level++) {
                NativeImage next = downsampleAlphaWeighted(current);
                if (current != baseImage) {
                    current.close();
                }
                current = next;
                current.upload(level, 0, 0, 0, 0, current.getWidth(), current.getHeight(), false, true, true, false);
            }
        } finally {
            if (current != baseImage) {
                current.close();
            }
        }

        texture.bind();
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, maxLevel);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER,
                maxLevel > 0 ? GL11.GL_LINEAR_MIPMAP_LINEAR : GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
    }

    private static NativeImage downsampleAlphaWeighted(NativeImage source) {
        int srcW = source.getWidth();
        int srcH = source.getHeight();
        int dstW = Math.max(1, srcW / 2);
        int dstH = Math.max(1, srcH / 2);
        NativeImage target = new NativeImage(dstW, dstH, false);

        for (int dy = 0; dy < dstH; dy++) {
            int sy0 = dy * 2;
            int sy1 = Math.min(srcH - 1, sy0 + 1);
            for (int dx = 0; dx < dstW; dx++) {
                int sx0 = dx * 2;
                int sx1 = Math.min(srcW - 1, sx0 + 1);

                long sumC0 = 0;
                long sumC1 = 0;
                long sumC2 = 0;
                long sumA = 0;
                int sampleCount = 0;

                for (int sy = sy0; sy <= sy1; sy++) {
                    for (int sx = sx0; sx <= sx1; sx++) {
                        int pixel = source.getPixelRGBA(sx, sy);
                        int a = (pixel >>> 24) & 0xFF;
                        if (a > 0) {
                            sumC0 += (pixel & 0xFFL) * a;
                            sumC1 += ((pixel >>> 8) & 0xFFL) * a;
                            sumC2 += ((pixel >>> 16) & 0xFFL) * a;
                            sumA += a;
                        }
                        sampleCount++;
                    }
                }

                if (sumA == 0 || sampleCount == 0) {
                    target.setPixelRGBA(dx, dy, 0);
                } else {
                    int outA = (int) Math.min(255, (sumA + (sampleCount / 2)) / sampleCount);
                    int outC0 = (int) Math.min(255, (sumC0 + (sumA / 2)) / sumA);
                    int outC1 = (int) Math.min(255, (sumC1 + (sumA / 2)) / sumA);
                    int outC2 = (int) Math.min(255, (sumC2 + (sumA / 2)) / sumA);
                    target.setPixelRGBA(dx, dy, (outA << 24) | (outC2 << 16) | (outC1 << 8) | outC0);
                }
            }
        }
        return target;
    }

    public static boolean isRegistered(String identifier) {
        return CACHE.containsKey(identifier);
    }

    public static ResourceLocation getCached(String identifier) {
        return CACHE.get(identifier);
    }

    /**
     * Releases all registered dynamic textures from GPU VRAM and clears memory caches.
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
        LOCATION_METADATA.clear();
        CACHE.clear();
    }
}
