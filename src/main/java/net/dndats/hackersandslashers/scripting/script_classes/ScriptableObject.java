package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.ast.ScriptEventBlock;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.HashMap;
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
}
