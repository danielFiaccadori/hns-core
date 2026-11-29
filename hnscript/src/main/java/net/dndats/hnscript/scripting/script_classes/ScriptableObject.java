package net.dndats.hnscript.scripting.script_classes;

import com.google.gson.JsonObject;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.components.ScriptComponentRegistry;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Base abstract class for all scriptable data objects loaded from .hns or .json definitions.
 * Provides unique resource identification, static constants, transient local variables,
 * persistent variables, modular components, and compiled procedural event blocks.
 */
public abstract class ScriptableObject {

    protected ResourceLocation id;
    protected final Map<String, Object> staticVariables = new HashMap<>();
    protected final Map<String, Object> initialLocalVariables = new HashMap<>();
    protected final Map<String, Object> persistentVariables = new HashMap<>();
    protected final Set<String> publicVariables = new HashSet<>();
    protected final Map<String, ScriptEventBlock> eventBlocks = new HashMap<>();
    protected final Map<String, Map<String, JsonObject>> events = new HashMap<>();
    protected transient Map<Class<? extends ScriptComponent>, ScriptComponent> components = new LinkedHashMap<>();

    public ScriptableObject() {
    }

    public ScriptableObject(ResourceLocation id) {
        this.id = id;
    }

    public ResourceLocation getId() {
        return this.id;
    }

    public ResourceLocation id() {
        return this.id;
    }

    public void setId(ResourceLocation id) {
        this.id = id;
    }

    public Map<String, Object> getStaticVariables() {
        return this.staticVariables;
    }

    public Map<String, Object> staticVariables() {
        return this.staticVariables;
    }

    public Map<String, Object> getInitialLocalVariables() {
        return this.initialLocalVariables;
    }

    public Map<String, Object> initialLocalVariables() {
        return this.initialLocalVariables;
    }

    public Map<String, Object> getPersistentVariables() {
        return this.persistentVariables;
    }

    public Map<String, Object> persistentVariables() {
        return this.persistentVariables;
    }

    public Set<String> getPublicVariables() {
        return this.publicVariables;
    }

    public Set<String> publicVariables() {
        return this.publicVariables;
    }

    public Map<String, Object> getDeclaredParameters() {
        return Collections.emptyMap();
    }

    public Map<String, ScriptEventBlock> getEventBlocks() {
        return this.eventBlocks;
    }

    public Map<String, ScriptEventBlock> eventBlocks() {
        return this.eventBlocks;
    }

    public ScriptEventBlock getEventBlock(String eventName) {
        if (eventName == null) {
            return null;
        }
        return this.eventBlocks.get(eventName);
    }

    public boolean hasEventBlocks() {
        return !this.eventBlocks.isEmpty();
    }

    public Map<String, Map<String, JsonObject>> getEvents() {
        return this.events;
    }

    public Map<String, Map<String, JsonObject>> events() {
        return this.events;
    }

    public boolean hasEvents() {
        return !this.events.isEmpty() || !this.eventBlocks.isEmpty();
    }

    public Map<String, JsonObject> getEventActions(String eventName) {
        if (eventName == null) {
            return Collections.emptyMap();
        }
        return this.events.getOrDefault(eventName, Collections.emptyMap());
    }

    public void populateFromParsedScript(ParsedHnsScript script) {
        if (script == null) {
            return;
        }
        if (script.staticVariables() != null) {
            this.staticVariables.putAll(script.staticVariables());
        }
        if (script.initialLocalVariables() != null) {
            this.initialLocalVariables.putAll(script.initialLocalVariables());
        }
        if (script.persistentVariables() != null) {
            this.persistentVariables.putAll(script.persistentVariables());
        }
        if (script.publicVariables() != null) {
            this.publicVariables.addAll(script.publicVariables());
        }
        if (script.eventBlocks() != null) {
            this.eventBlocks.putAll(script.eventBlocks());
        }
    }

    public void parseEventsFromJson(JsonObject json) {
        if (json == null || !json.has("events") || !json.get("events").isJsonObject()) {
            return;
        }
        JsonObject eventsObj = json.getAsJsonObject("events");
        for (String eventName : eventsObj.keySet()) {
            if (eventsObj.get(eventName).isJsonObject()) {
                JsonObject actionsObj = eventsObj.getAsJsonObject(eventName);
                Map<String, JsonObject> actions = new HashMap<>();
                for (String actionName : actionsObj.keySet()) {
                    if (actionsObj.get(actionName).isJsonObject()) {
                        actions.put(actionName, actionsObj.getAsJsonObject(actionName));
                    }
                }
                this.events.put(eventName, actions);
            }
        }
    }

    private Map<Class<? extends ScriptComponent>, ScriptComponent> ensureComponentsMap() {
        if (this.components == null) {
            this.components = new LinkedHashMap<>();
        }
        return this.components;
    }

    public <T extends ScriptComponent> void addComponent(T component) {
        if (component == null) {
            return;
        }
        ensureComponentsMap().put(component.getClass(), component);
        component.applyTo(this);
    }

    @SuppressWarnings("unchecked")
    public <T extends ScriptComponent> T getComponent(Class<T> type) {
        if (type == null || this.components == null) {
            return null;
        }
        return (T) this.components.get(type);
    }

    public boolean hasComponent(Class<? extends ScriptComponent> type) {
        return type != null && this.components != null && this.components.containsKey(type);
    }

    public void removeComponent(Class<? extends ScriptComponent> type) {
        if (type != null && this.components != null) {
            this.components.remove(type);
        }
    }

    public Collection<ScriptComponent> getComponents() {
        return Collections.unmodifiableCollection(ensureComponentsMap().values());
    }

    public void copyComponentsFrom(ScriptableObject other) {
        if (other == null) {
            return;
        }
        for (ScriptComponent component : other.getComponents()) {
            addComponent(component);
        }
    }

    public void populateLooseComponents(JsonObject rootJson) {
        ScriptComponentRegistry.populateLooseComponents(this, rootJson);
    }

    public ScriptEventCapability getEventCapability() {
        HnsObject meta = getClass().getAnnotation(HnsObject.class);
        return meta != null ? meta.capability() : ScriptEventCapability.COMBAT_AND_VISUAL;
    }
}
