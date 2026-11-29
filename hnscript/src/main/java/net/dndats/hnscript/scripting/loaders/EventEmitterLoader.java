package net.dndats.hnscript.scripting.loaders;

import com.google.gson.JsonElement;
import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.scripting.execution.PublicScriptRegistry;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.script_classes.EventEmitterDefinition;
import net.dndats.hnscript.utils.FancyLogger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads global {@code event_emitter} scripts from {@code data/<namespace>/scripts/event_emitters/}.
 * Stores definitions ordered from highest priority to lowest priority.
 */
public class EventEmitterLoader extends HnsScriptReloadListener {

    private static final Comparator<EventEmitterDefinition> PRIORITY_ORDER =
            Comparator.<EventEmitterDefinition>comparingInt(def -> def.priority)
                    .reversed()
                    .thenComparing(def -> def.getId() != null ? def.getId().toString() : "");

    public static final EventEmitterLoader INSTANCE = new EventEmitterLoader();

    private final Map<ResourceLocation, EventEmitterDefinition> emitters = new HashMap<>();
    private volatile List<EventEmitterDefinition> orderedEmitters = Collections.emptyList();

    public EventEmitterLoader() {
        super("scripts/event_emitters", "event_emitter");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> object, ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<ResourceLocation, EventEmitterDefinition> loaded = new HashMap<>();

        for (Map.Entry<ResourceLocation, JsonElement> entry : object.entrySet()) {
            ResourceLocation fileId = entry.getKey();
            JsonElement element = entry.getValue();
            if (!element.isJsonObject()) {
                continue;
            }
            try {
                ParsedHnsScript parsed = getParsedScript(fileId);
                EventEmitterDefinition emitter = parsed != null
                        ? EventEmitterDefinition.fromParsedScript(parsed, fileId)
                        : EventEmitterDefinition.fromJson(element.getAsJsonObject(), fileId);

                if (emitter != null && emitter.getId() != null) {
                    loaded.put(emitter.getId(), emitter);
                }
            } catch (Exception e) {
                FancyLogger.recordDatapackError(
                        "EVENT_EMITTER_LOAD_ERROR",
                        fileId.toString(),
                        e.getMessage(),
                        "Verify event_emitter setup { id = \"...\" } syntax."
                );
            }
        }

        replaceAll(loaded);
        HnScriptMod.LOGGER.info("Loaded {} global event emitters from datapacks", this.orderedEmitters.size());
    }

    /**
     * Atomically replaces all loaded global event emitters and refreshes priority ordering.
     *
     * @param replacement New emitter definitions keyed by canonical ID.
     */
    public void replaceAll(@Nullable Map<ResourceLocation, EventEmitterDefinition> replacement) {
        this.emitters.clear();
        if (replacement != null) {
            this.emitters.putAll(replacement);
        }
        PublicScriptRegistry.replaceCategory("event_emitter", this.emitters.values());
        rebuildOrderedList();
    }

    /**
     * Registers a single emitter definition dynamically or from test harnesses.
     */
    public void registerEmitter(@Nullable EventEmitterDefinition emitter) {
        if (emitter == null || emitter.getId() == null) {
            return;
        }
        this.emitters.put(emitter.getId(), emitter);
        PublicScriptRegistry.replaceCategory("event_emitter", this.emitters.values());
        rebuildOrderedList();
    }

    private void rebuildOrderedList() {
        List<EventEmitterDefinition> sorted = new ArrayList<>();
        for (EventEmitterDefinition def : this.emitters.values()) {
            if (def != null && def.enabled) {
                sorted.add(def);
            }
        }
        sorted.sort(PRIORITY_ORDER);
        this.orderedEmitters = Collections.unmodifiableList(sorted);
    }

    /**
     * Returns all enabled global event emitters sorted by descending priority.
     */
    public List<EventEmitterDefinition> getOrderedEmitters() {
        return this.orderedEmitters;
    }

    /**
     * Returns an unmodifiable snapshot of all loaded emitters by canonical ID.
     */
    public Map<ResourceLocation, EventEmitterDefinition> getAllEmitters() {
        return Collections.unmodifiableMap(this.emitters);
    }

    /**
     * Retrieves an emitter by canonical resource ID.
     */
    @Nullable
    public EventEmitterDefinition getEmitter(@Nullable ResourceLocation id) {
        return id != null ? this.emitters.get(id) : null;
    }
}

