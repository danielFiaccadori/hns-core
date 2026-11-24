package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.ast.ScriptEventBlock;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.components.ScriptComponent;
import net.dndats.hackersandslashers.scripting.components.ScriptComponentRegistry;
import net.dndats.hackersandslashers.scripting.events.ScriptEventCapability;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Base abstract class for all scriptable data objects loaded from .hns or .json definitions.
 * Provides unique resource identification, static constants, transient local variables,
 * persistent variables, and compiled procedural event blocks.
 */
public abstract class ScriptableObject {

    protected ResourceLocation id;
    protected final Map<String, Object> staticVariables = new HashMap<>();
    protected final Map<String, Object> initialLocalVariables = new HashMap<>();
    protected final Map<String, Object> persistentVariables = new HashMap<>();
    protected final Map<String, ScriptEventBlock> eventBlocks = new HashMap<>();
    protected final Map<String, Map<String, JsonObject>> events = new HashMap<>();
    protected transient Map<Class<? extends ScriptComponent>, ScriptComponent> components = new LinkedHashMap<>();

    public ScriptableObject() {
    }

    public ScriptableObject(ResourceLocation id) {
        this.id = id;
    }

    /**
     * Gets the unique resource identifier of this scriptable object.
     *
     * @return The resource location ID.
     */
    public ResourceLocation getId() {
        return this.id;
    }

    /**
     * Record-style getter for the resource location identifier.
     *
     * @return The resource location ID.
     */
    public ResourceLocation id() {
        return this.id;
    }

    /**
     * Sets the unique resource identifier.
     *
     * @param id The resource location ID to set.
     */
    public void setId(ResourceLocation id) {
        this.id = id;
    }

    /**
     * Gets the map of static/file-level variables declared in this script.
     *
     * @return Map of variable names to constant values.
     */
    public Map<String, Object> getStaticVariables() {
        return this.staticVariables;
    }

    /**
     * Record-style getter for the static variables map.
     *
     * @return Map of variable names to constant values.
     */
    public Map<String, Object> staticVariables() {
        return this.staticVariables;
    }

    /**
     * Gets initial local variable declarations and defaults.
     *
     * @return Map of variable names to initial default values.
     */
    public Map<String, Object> getInitialLocalVariables() {
        return this.initialLocalVariables;
    }

    /**
     * Record-style getter for initial local variables.
     *
     * @return Map of variable names to initial default values.
     */
    public Map<String, Object> initialLocalVariables() {
        return this.initialLocalVariables;
    }

    /**
     * Gets persistent variable declarations and defaults.
     *
     * @return Map of variable names to initial persistent defaults.
     */
    public Map<String, Object> getPersistentVariables() {
        return this.persistentVariables;
    }

    /**
     * Record-style getter for persistent variables.
     *
     * @return Map of variable names to initial persistent defaults.
     */
    public Map<String, Object> persistentVariables() {
        return this.persistentVariables;
    }

    /**
     * Returns declared {@code param var} parameter defaults configured on this definition, if supported.
     *
     * @return Unmodifiable map of parameter names to default values.
     */
    public Map<String, Object> getDeclaredParameters() {
        return Collections.emptyMap();
    }

    /**
     * Gets the compiled procedural event blocks.
     *
     * @return Map of event names to ScriptEventBlocks.
     */
    public Map<String, ScriptEventBlock> getEventBlocks() {
        return this.eventBlocks;
    }

    /**
     * Record-style getter for compiled event blocks.
     *
     * @return Map of event names to ScriptEventBlocks.
     */
    public Map<String, ScriptEventBlock> eventBlocks() {
        return this.eventBlocks;
    }

    /**
     * Retrieves a compiled event block by event trigger name.
     *
     * @param eventName The event identifier.
     * @return The compiled ScriptEventBlock, or null if absent.
     */
    public ScriptEventBlock getEventBlock(String eventName) {
        if (eventName == null) {
            return null;
        }
        return this.eventBlocks.get(eventName);
    }

    /**
     * Checks if this object has any compiled procedural event blocks.
     *
     * @return True if at least one event block is compiled.
     */
    public boolean hasEventBlocks() {
        return !this.eventBlocks.isEmpty();
    }

    /**
     * Gets the legacy combat event listeners registered to this scriptable object.
     *
     * @return Map of event names to their configured actions and parameters.
     */
    public Map<String, Map<String, JsonObject>> getEvents() {
        return this.events;
    }

    /**
     * Record-style getter for the legacy combat events map.
     *
     * @return Map of event names to their configured actions and parameters.
     */
    public Map<String, Map<String, JsonObject>> events() {
        return this.events;
    }

    /**
     * Checks if this scriptable object has any registered combat events.
     *
     * @return True if at least one event is registered, false otherwise.
     */
    public boolean hasEvents() {
        return !this.events.isEmpty() || !this.eventBlocks.isEmpty();
    }

    /**
     * Retrieves the map of actions for a given event name.
     *
     * @param eventName The event identifier.
     * @return Map of action names to parameter JsonObjects, or an empty map if absent.
     */
    public Map<String, JsonObject> getEventActions(String eventName) {
        if (eventName == null) {
            return Collections.emptyMap();
        }
        return this.events.getOrDefault(eventName, Collections.emptyMap());
    }

    /**
     * Populates script variables and compiled event blocks from a ParsedHnsScript.
     *
     * @param script The parsed script container.
     */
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
        if (script.eventBlocks() != null) {
            this.eventBlocks.putAll(script.eventBlocks());
        }
    }

    /**
     * Parses the "events" block from a JsonObject into this object's legacy events map.
     *
     * @param json The root JsonObject.
     */
    protected void parseEventsFromJson(JsonObject json) {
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

    /**
     * Attaches a {@link ScriptComponent} to this object and synchronizes its fields via {@link ScriptComponent#applyTo}.
     *
     * @param component The component to attach.
     * @param <T>       Component concrete type.
     */
    public <T extends ScriptComponent> void addComponent(T component) {
        if (component == null) {
            return;
        }
        ensureComponentsMap().put(component.getClass(), component);
        component.applyTo(this);
    }

    /**
     * Retrieves an attached component by its class.
     *
     * @param type The component class.
     * @param <T>  Component concrete type.
     * @return The component instance, or {@code null} if not attached.
     */
    @SuppressWarnings("unchecked")
    public <T extends ScriptComponent> T getComponent(Class<T> type) {
        if (type == null || this.components == null) {
            return null;
        }
        return (T) this.components.get(type);
    }

    /**
     * Checks whether a component of the specified type is attached.
     *
     * @param type The component class.
     * @return {@code true} if present.
     */
    public boolean hasComponent(Class<? extends ScriptComponent> type) {
        return type != null && this.components != null && this.components.containsKey(type);
    }

    /**
     * Removes an attached component of the specified type if present.
     *
     * @param type The component class.
     */
    public void removeComponent(Class<? extends ScriptComponent> type) {
        if (type != null && this.components != null) {
            this.components.remove(type);
        }
    }

    /**
     * Returns the immutable collection of ability IDs attached to this object via {@link AbilitiesComponent}.
     *
     * @return Collection of attached ability {@link ResourceLocation} IDs, or an empty collection if none are attached.
     */
    public Collection<ResourceLocation> getAttachedAbilityIds() {
        AbilitiesComponent comp = getComponent(AbilitiesComponent.class);
        return comp != null ? comp.getAbilityIds() : Collections.emptyList();
    }

    /**
     * Returns the immutable ordered list of attached {@link AbilitiesComponent.AbilityEntry} items
     * including per-instance parameter overrides.
     */
    public List<AbilitiesComponent.AbilityEntry> getAttachedAbilityEntries() {
        AbilitiesComponent comp = getComponent(AbilitiesComponent.class);
        return comp != null ? comp.getEntries() : Collections.emptyList();
    }

    /**
     * Returns an unmodifiable view of all components attached to this object.
     *
     * @return Collection of attached {@link ScriptComponent}s.
     */
    public Collection<ScriptComponent> getComponents() {
        return Collections.unmodifiableCollection(ensureComponentsMap().values());
    }

    /**
     * Copies all components from another {@link ScriptableObject} onto this instance and applies them.
     *
     * @param other Source scriptable object.
     */
    public void copyComponentsFrom(ScriptableObject other) {
        if (other == null) {
            return;
        }
        for (ScriptComponent component : other.getComponents()) {
            addComponent(component);
        }
    }

    /**
     * Parses loose root-level component definitions from {@code rootJson} and attaches them to this object.
     *
     * @param rootJson The parsed root JSON object.
     */
    protected void populateLooseComponents(JsonObject rootJson) {
        ScriptComponentRegistry.populateLooseComponents(this, rootJson);
    }

    /**
     * Returns the event capability badge declaring which event domains and actions
     * this scriptable object supports.
     */
    public ScriptEventCapability getEventCapability() {
        return ScriptEventCapability.COMBAT_AND_VISUAL;
    }
}
