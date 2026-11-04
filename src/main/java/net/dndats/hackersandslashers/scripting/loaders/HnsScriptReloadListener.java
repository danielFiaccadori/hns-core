package net.dndats.hackersandslashers.scripting.loaders;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.HnsParserHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Abstract reload listener for Hackers 'n Slashers script systems.
 * Scans for .hns script files with priority, falling back to legacy .json files.
 * Automatically delegates parsing to HnsExtensionInterpreter and provides a standard
 * Map of ResourceLocation to JsonElement for the apply phase.
 */
public abstract class HnsScriptReloadListener extends SimplePreparableReloadListener<Map<ResourceLocation, JsonElement>> {

    private final String directory;

    protected HnsScriptReloadListener(String directory) {
        this.directory = directory;
    }

    public String getDirectory() {
        return directory;
    }

    @Override
    protected @NotNull Map<ResourceLocation, JsonElement> prepare(@NotNull ResourceManager resourceManager,
                                                                   @NotNull ProfilerFiller profiler) {
        Map<ResourceLocation, JsonElement> result = new HashMap<>();
        Set<ResourceLocation> hnsLoadedIds = new HashSet<>();

        String prefix = this.directory;
        int prefixLength = prefix.length() + 1; // Accounts for trailing directory slash

        Map<ResourceLocation, Resource> resources = resourceManager.listResources(prefix,
                path -> HnsParserHelper.isSupportedScript(path.getPath()));

        for (Map.Entry<ResourceLocation, Resource> entry : resources.entrySet()) {
            ResourceLocation fileLocation = entry.getKey();
            String fullPath = fileLocation.getPath();

            if (fullPath.length() <= prefixLength) {
                continue;
            }

            String relativePath = fullPath.substring(prefixLength);
            String cleanPath = HnsParserHelper.stripScriptExtension(relativePath);
            ResourceLocation cleanId = ResourceLocation.fromNamespaceAndPath(fileLocation.getNamespace(), cleanPath);

            boolean isHns = HnsParserHelper.isHnsFile(fullPath);

            // Skip legacy .json if an .hns file for this identifier has already been loaded
            if (!isHns && hnsLoadedIds.contains(cleanId)) {
                continue;
            }

            try (InputStream stream = entry.getValue().open()) {
                JsonObject json = HnsExtensionInterpreter.interpret(stream, fileLocation.toString());
                if (json != null) {
                    result.put(cleanId, json);
                    if (isHns) {
                        hnsLoadedIds.add(cleanId);
                    }
                }
            } catch (Exception e) {
                FancyLogger.recordDatapackError("HNS_RELOAD_ERROR", fileLocation.toString(),
                        "Failed to load script: " + e.getMessage(), "Verify file accessibility and syntax.");
                HackersAndSlashers.LOGGER.error("Failed to read script resource {}:", fileLocation, e);
            }
        }

        return result;
    }
}

