package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Stateless utility helper for resolving HnScript object references from short IDs,
 * qualified resource IDs, or full datapack paths (e.g. {@code data/<ns>/.../<id>.hns}).
 */
public final class ScriptIdHelper {

    private ScriptIdHelper() {
    }

    /**
     * Resolves a raw script identifier or datapack path into a {@link ResourceLocation},
     * defaulting unqualified identifiers to the {@code hackersandslashers} namespace.
     *
     * @param raw Reference string, short ID, or datapack file path.
     * @return Normalized {@link ResourceLocation}, or {@code null} if null/blank/{@code "null"}.
     */
    @Nullable
    public static ResourceLocation resolveScriptId(@Nullable String raw) {
        return resolveScriptId(raw, HackersAndSlashers.MODID);
    }

    /**
     * Resolves a raw script identifier or datapack path into a {@link ResourceLocation},
     * automatically extracting namespace and simple name from {@code data/<ns>/.../<name>} paths.
     *
     * @param raw              Reference string, short ID, or datapack file path.
     * @param defaultNamespace Default namespace applied when none is specified.
     * @return Normalized {@link ResourceLocation}, or {@code null} if invalid or blank.
     */
    @Nullable
    public static ResourceLocation resolveScriptId(@Nullable String raw, @Nullable String defaultNamespace) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = HnsParserHelper.stripScriptExtension(raw.trim());
        if (trimmed.isEmpty() || "null".equalsIgnoreCase(trimmed)) {
            return null;
        }

        String fallbackNs = (defaultNamespace != null && !defaultNamespace.isBlank())
                ? defaultNamespace.trim()
                : HackersAndSlashers.MODID;

        if (trimmed.startsWith("data/")) {
            String afterData = trimmed.substring("data/".length());
            int firstSlash = afterData.indexOf('/');
            if (firstSlash > 0) {
                String ns = afterData.substring(0, firstSlash);
                String simple = HnsParserHelper.extractSimpleFileName(afterData.substring(firstSlash + 1));
                if (!ns.isBlank() && !simple.isBlank()) {
                    return ResourceLocation.tryBuild(ns, simple);
                }
            }
        }

        if (trimmed.contains(":")) {
            return ResourceLocation.tryParse(trimmed);
        }

        String normalizedPath = trimmed.contains("/") ? HnsParserHelper.extractSimpleFileName(trimmed) : trimmed;
        return normalizedPath.isEmpty() ? null : ResourceLocation.tryBuild(fallbackNs, normalizedPath);
    }
}

