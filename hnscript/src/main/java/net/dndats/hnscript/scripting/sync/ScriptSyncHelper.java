package net.dndats.hnscript.scripting.sync;

import com.google.gson.Gson;
import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.loaders.EventEmitterLoader;
import net.dndats.hnscript.scripting.loaders.HnsScriptReloadListener;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.registry.ScriptDomainDescriptor;
import net.dndats.hnscript.scripting.registry.ScriptDomainRegistry;
import net.dndats.hnscript.scripting.script_classes.EventEmitterDefinition;
import net.dndats.hnscript.utils.helper.CombatEventParser;
import net.minecraft.resources.ResourceLocation;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Helper responsible for collecting raw datapack script sources on the server,
 * compressing them with GZIP for multiplayer transport, and recompiling script objects
 * across all domains registered in {@link ScriptDomainRegistry}.
 */
public final class ScriptSyncHelper {

    public static final String CATEGORY_EVENT_EMITTERS = "event_emitters";

    private static final Gson GSON = new Gson();
    private static final List<Runnable> POST_SYNC_HOOKS = new CopyOnWriteArrayList<>();

    private ScriptSyncHelper() {
    }

    /**
     * Registers a host callback invoked after {@link #applySyncedBundle(SyncBundle)} completes
     * (e.g., clearing item-script lookup caches).
     */
    public static void registerPostSyncHook(Runnable hook) {
        if (hook != null) {
            POST_SYNC_HOOKS.add(hook);
        }
    }

    public static class CategorySyncData {
        public Map<String, String> hnsSources = new HashMap<>();
        public Map<String, String> sourceNames = new HashMap<>();

        public CategorySyncData() {
        }

        public CategorySyncData(Map<String, String> hnsSources) {
            this(hnsSources, null);
        }

        public CategorySyncData(Map<String, String> hnsSources, Map<String, String> sourceNames) {
            if (hnsSources != null) {
                this.hnsSources.putAll(hnsSources);
            }
            if (sourceNames != null) {
                this.sourceNames.putAll(sourceNames);
            }
        }
    }

    public static class SyncBundle {
        public Map<String, CategorySyncData> categories = new HashMap<>();

        public SyncBundle() {
        }
    }

    public static SyncBundle captureServerBundle() {
        SyncBundle bundle = new SyncBundle();
        for (ScriptDomainDescriptor descriptor : ScriptDomainRegistry.getAllDescriptors()) {
            bundle.categories.put(descriptor.syncCategory(), captureLoader(descriptor.loader()));
        }
        return bundle;
    }

    private static CategorySyncData captureLoader(HnsScriptReloadListener loader) {
        if (loader == null) {
            return new CategorySyncData();
        }
        Map<String, String> hnsMap = new HashMap<>();
        loader.getRawHnsSourcesSnapshot().forEach((id, src) -> hnsMap.put(id.toString(), src));

        Map<String, String> sourceNamesMap = new HashMap<>();
        loader.getParsedSourceNamesSnapshot().forEach((id, srcName) -> sourceNamesMap.put(id.toString(), srcName));

        return new CategorySyncData(hnsMap, sourceNamesMap);
    }

    public static byte[] compressBundle(SyncBundle bundle) {
        String json = GSON.toJson(bundle != null ? bundle : new SyncBundle());
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(baos)) {
            gzip.write(json.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("Failed to GZIP compress synced script bundle", e);
        }
        return baos.toByteArray();
    }

    public static SyncBundle decompressBundle(byte[] compressedBytes) {
        if (compressedBytes == null || compressedBytes.length == 0) {
            return new SyncBundle();
        }
        try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(compressedBytes))) {
            String json = new String(gzip.readAllBytes(), StandardCharsets.UTF_8);
            SyncBundle bundle = GSON.fromJson(json, SyncBundle.class);
            return bundle != null ? bundle : new SyncBundle();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to GZIP decompress synced script bundle", e);
        }
    }

    public static void applySyncedBundle(SyncBundle bundle) {
        if (bundle == null || bundle.categories == null) {
            return;
        }
        for (ScriptDomainDescriptor descriptor : ScriptDomainRegistry.getAllDescriptors()) {
            descriptor.applySyncData(bundle.categories.get(descriptor.syncCategory()));
        }
        CombatEventParser.clearCache();
        for (Runnable hook : POST_SYNC_HOOKS) {
            hook.run();
        }
    }

    public static void applyEventEmitters(CategorySyncData data) {
        Map<ResourceLocation, EventEmitterDefinition> loaded = new HashMap<>();
        if (data != null) {
            forEachEntry(data, (id, parsed) -> {
                EventEmitterDefinition emitter = EventEmitterDefinition.fromParsedScript(parsed, id);
                if (emitter.getId() != null) {
                    loaded.put(emitter.getId(), emitter);
                }
            });
        }
        EventEmitterLoader.INSTANCE.replaceAll(loaded);
    }

    /**
     * Iterates decoded {@code .hns} script entries in a {@link CategorySyncData} container,
     * invoking the parser and forwarding errors to the logger.
     */
    public static void forEachEntry(
            CategorySyncData data,
            BiConsumer<ResourceLocation, ParsedHnsScript> hnsConsumer
    ) {
        if (data.hnsSources != null) {
            for (Map.Entry<String, String> entry : data.hnsSources.entrySet()) {
                ResourceLocation id = ResourceLocation.tryParse(entry.getKey());
                if (id == null) continue;
                String sourceName = (data.sourceNames != null)
                        ? data.sourceNames.getOrDefault(entry.getKey(), entry.getKey())
                        : entry.getKey();
                try {
                    ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(entry.getValue(), sourceName);
                    if (parsed != null) {
                        hnsConsumer.accept(id, parsed);
                    }
                } catch (Exception e) {
                    HnScriptMod.LOGGER.error("Failed to recompile synced .hns script {}: {}", entry.getKey(), e.getMessage());
                }
            }
        }
    }
}
