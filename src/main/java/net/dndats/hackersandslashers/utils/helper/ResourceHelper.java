package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.InputStream;
import java.util.Base64;
import java.util.Optional;

/**
 * Common utility helper for resolving relative resource paths, detecting and cleaning
 * Base64 image payloads, and safely loading raw byte streams from ResourceManagers.
 */
public class ResourceHelper {

    private static final String DATA_IMAGE_PREFIX = "data:image/";
    private static final String BASE64_MARKER = ";base64,";

    /**
     * Checks if a string represents an embedded Base64 image.
     *
     * @param input Raw input string.
     * @return True if input starts with data URI or appears to be a Base64 image string.
     */
    public static boolean isBase64Image(String input) {
        if (input == null || input.isBlank()) {
            return false;
        }
        String trimmed = input.trim();
        if (trimmed.startsWith(DATA_IMAGE_PREFIX) || trimmed.startsWith("iVBORw0K")) {
            return true;
        }

        String lower = trimmed.toLowerCase();
        if (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".json")) {
            return false;
        }

        // If string is long enough and contains no spaces, test if it decodes as valid Base64
        if (trimmed.length() > 32 && !trimmed.contains(" ") && !trimmed.contains("\n")) {
            try {
                Base64.getDecoder().decode(cleanBase64(trimmed));
                return true;
            } catch (IllegalArgumentException ignored) {
                return false;
            }
        }

        return false;
    }

    /**
     * Strips data URI metadata from a Base64 string if present, returning pure Base64 content.
     *
     * @param input Raw Base64 or Data URI string.
     * @return Cleaned Base64 string ready for decoding.
     */
    public static String cleanBase64(String input) {
        if (input == null) {
            return "";
        }
        String trimmed = input.trim();
        int base64Index = trimmed.indexOf(BASE64_MARKER);
        if (base64Index != -1) {
            return trimmed.substring(base64Index + BASE64_MARKER.length()).trim();
        }
        return trimmed;
    }

    /**
     * Resolves a path relative to a context ResourceLocation, or parses an absolute ResourceLocation.
     *
     * <p>Examples:
     * <ul>
     *   <li>Context: any, Path: "data/hackersandslashers/icons/rune_flourish.png"
     *       -&gt; "hackersandslashers:icons/rune_flourish.png"</li>
     *   <li>Context: "hackersandslashers:augments/runes/fire_rune", Path: "flourish.png"
     *       -&gt; "hackersandslashers:augments/runes/flourish.png"</li>
     *   <li>Context: any, Path: "irons_spellbooks:textures/gui/icon.png"
     *       -&gt; "irons_spellbooks:textures/gui/icon.png"</li>
     * </ul>
     *
     * @param contextLocation The base ResourceLocation providing namespace and directory folder context.
     * @param pathString      The path string to resolve.
     * @return Resolved ResourceLocation or null if invalid.
     */
    public static ResourceLocation resolvePath(ResourceLocation contextLocation, String pathString) {
        if (pathString == null || pathString.isBlank()) {
            return null;
        }

        // If input is Base64 data, it is not a ResourceLocation path
        if (isBase64Image(pathString)) {
            return null;
        }

        String trimmed = pathString.trim().replace('\\', '/');

        // 1. If explicit data/ or assets/ prefix exists
        if (trimmed.startsWith("data/")) {
            String withoutData = trimmed.substring("data/".length());
            int slashIndex = withoutData.indexOf('/');
            if (slashIndex != -1) {
                String namespace = withoutData.substring(0, slashIndex);
                String path = withoutData.substring(slashIndex + 1);
                return ResourceLocation.tryBuild(namespace, path);
            }
        } else if (trimmed.startsWith("assets/")) {
            String withoutAssets = trimmed.substring("assets/".length());
            int slashIndex = withoutAssets.indexOf('/');
            if (slashIndex != -1) {
                String namespace = withoutAssets.substring(0, slashIndex);
                String path = withoutAssets.substring(slashIndex + 1);
                return ResourceLocation.tryBuild(namespace, path);
            }
        }

        // 2. If explicit namespace exists (e.g. "modid:path/image.png")
        if (trimmed.contains(":")) {
            return ResourceLocation.tryParse(trimmed);
        }

        // 3. Relative resolution based on context location
        String cleanRelative = trimmed.startsWith("./") ? trimmed.substring(2) : trimmed;
        if (cleanRelative.startsWith("/")) {
            cleanRelative = cleanRelative.substring(1);
        }

        if (contextLocation != null) {
            String parentPath = contextLocation.getPath();
            int lastSlash = parentPath.lastIndexOf('/');
            String folder = lastSlash != -1 ? parentPath.substring(0, lastSlash + 1) : "";
            return ResourceLocation.tryBuild(contextLocation.getNamespace(), folder + cleanRelative);
        }

        // 4. Fallback to default modid
        return ResourceLocation.tryBuild(HackersAndSlashers.MODID, cleanRelative);
    }

    /**
     * Safely reads all bytes of a resource from the given ResourceManager or classpath fallback.
     *
     * @param resourceManager The active ResourceManager.
     * @param location        The target ResourceLocation.
     * @return Byte array of the resource, or null if not found or read error.
     */
    public static byte[] readBytes(ResourceManager resourceManager, ResourceLocation location) {
        if (location == null) {
            return null;
        }

        if (resourceManager != null) {
            try {
                Optional<Resource> resourceOpt = resourceManager.getResource(location);
                if (resourceOpt.isPresent()) {
                    try (InputStream is = resourceOpt.get().open()) {
                        return is.readAllBytes();
                    }
                }
            } catch (Exception e) {
                HackersAndSlashers.LOGGER.warn("Failed to read resource bytes from '{}': {}", location, e.getMessage());
            }
        }

        // Fallback: try reading directly from classpath (e.g. data/<namespace>/<path> or assets/<namespace>/<path>)
        try {
            String dataPath = "/data/" + location.getNamespace() + "/" + location.getPath();
            try (InputStream is = ResourceHelper.class.getResourceAsStream(dataPath)) {
                if (is != null) {
                    return is.readAllBytes();
                }
            }
            String assetsPath = "/assets/" + location.getNamespace() + "/" + location.getPath();
            try (InputStream is = ResourceHelper.class.getResourceAsStream(assetsPath)) {
                if (is != null) {
                    return is.readAllBytes();
                }
            }
        } catch (Exception ignored) {
        }

        return null;
    }

    /**
     * Safely reads a resource from the ResourceManager and encodes it to a Base64 string.
     *
     * @param resourceManager The active ResourceManager.
     * @param location        The target ResourceLocation.
     * @return Base64 encoded string, or null if not found.
     */
    public static String readAsBase64(ResourceManager resourceManager, ResourceLocation location) {
        byte[] bytes = readBytes(resourceManager, location);
        if (bytes != null && bytes.length > 0) {
            return Base64.getEncoder().encodeToString(bytes);
        }
        return null;
    }
}
