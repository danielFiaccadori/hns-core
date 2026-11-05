package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Base abstract class for all scriptable data objects loaded from .hns or .json definitions.
 * Provides unique resource identification, file-level static constants, and combat event bindings.
 */
public abstract class ScriptableObject {

    protected ResourceLocation id;
    protected final Map<String, Object> staticVariables = new HashMap<>();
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
     * Gets the combat event listeners registered to this scriptable object.
     *
     * @return Map of event names to their configured actions and parameters.
     */
    public Map<String, Map<String, JsonObject>> getEvents() {
        return this.events;
    }

    /**
     * Record-style getter for the combat events map.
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
        return !this.events.isEmpty();
    }

    /**
     * Retrieves the map of actions for a given event name.
     *
     * @param eventName The event identifier.
     * @return Map of action names to parameter JsonObjects, or an empty map if absent.
     */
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
     * Parses the "events" block from a JsonObject into this object's events map.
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
