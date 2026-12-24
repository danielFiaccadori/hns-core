package net.dndats.hnscript.utils.helper;

import net.dndats.hnscript.HnScriptMod;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public final class ScriptIdHelper {

    private ScriptIdHelper() {
    }

    @Nullable
    public static ResourceLocation resolveScriptId(@Nullable String raw) {
        return resolveScriptId(raw, HnScriptMod.defaultNamespace());
    }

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
                : HnScriptMod.defaultNamespace();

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

