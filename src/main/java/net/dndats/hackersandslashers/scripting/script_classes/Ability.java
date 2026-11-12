package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/**
 * Generic base ScriptableObject representing an activatable or passive combat ability.
 * Supports duration tracking, dynamic properties, and lifecycle event blocks.
 */
public class Ability extends ScriptableObject {

    protected String icon = null;
    protected int durationTicks = 0;
    protected final Map<String, Object> properties = new HashMap<>();

    public Ability() {
        super();
    }

    public Ability(ResourceLocation id) {
        super(id);
    }

    /**
     * Gets the icon texture path or Base64 payload for this ability.
     *
     * @return The raw icon string or null if not defined.
     */
    public String getIcon() {
        return this.icon;
    }

    /**
     * Sets the icon texture path or Base64 payload for this ability.
     *
     * @param icon The raw icon string or Base64 payload.
     */
    public void setIcon(String icon) {
        this.icon = icon;
    }

    /**
     * Record-style accessor for the icon string.
     *
     * @return The raw icon string or null if not defined.
     */
    public String icon() {
        return this.icon;
    }

    /**
     * Gets the active duration of the ability in game ticks.
     *
     * @return Duration in ticks.
     */
    public int getDurationTicks() {
        return this.durationTicks;
    }

    /**
     * Sets the active duration of the ability in game ticks.
     *
     * @param durationTicks Duration in ticks.
     */
    public void setDurationTicks(int durationTicks) {
        this.durationTicks = durationTicks;
    }

    /**
     * Record-style accessor for duration ticks.
     *
     * @return Duration in ticks.
     */
    public int durationTicks() {
        return this.durationTicks;
    }

    /**
     * Gets the procedural property map of the ability.
     *
     * @return Property map.
     */
    public Map<String, Object> getProperties() {
        return this.properties;
    }

    /**
     * Record-style accessor for procedural properties.
     *
     * @return Property map.
     */
    public Map<String, Object> properties() {
        return this.properties;
    }

    /**
     * Factory method to deserialize an Ability from JSON.
     *
     * @param json JsonObject representing ability definition.
     * @return New Ability instance.
     */
    public static Ability fromJson(JsonObject json) {
        Ability ability = new Ability();
        populateAbilityFromJson(ability, json);
        return ability;
    }

    /**
     * Populates common Ability fields from a JSON representation.
     *
     * @param ability Target ability instance.
     * @param json    JsonObject containing serialized fields.
     */
    protected static void populateAbilityFromJson(Ability ability, JsonObject json) {
        if (json.has("id")) {
            ability.setId(ResourceLocation.parse(json.get("id").getAsString()));
        }

        if (json.has("icon")) {
            ability.setIcon(json.get("icon").getAsString());
        } else if (json.has("abilityIcon")) {
            ability.setIcon(json.get("abilityIcon").getAsString());
        }

        if (json.has("duration")) {
            ability.setDurationTicks(json.get("duration").getAsInt());
        } else if (json.has("durationTicks")) {
            ability.setDurationTicks(json.get("durationTicks").getAsInt());
        }

        // Store arbitrary properties for procedural scripting access
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            String key = entry.getKey();
            if (!key.equals("id") && !key.equals("duration") && !key.equals("durationTicks")
                    && !key.equals("events") && !key.equals("icon") && !key.equals("abilityIcon")) {
                JsonElement elem = entry.getValue();
                if (elem.isJsonPrimitive()) {
                    if (elem.getAsJsonPrimitive().isNumber()) {
                        ability.properties.put(key, elem.getAsNumber());
                    } else if (elem.getAsJsonPrimitive().isBoolean()) {
                        ability.properties.put(key, elem.getAsBoolean());
                    } else {
                        ability.properties.put(key, elem.getAsString());
                    }
                }
            }
        }
    }
}

