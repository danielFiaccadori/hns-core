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

    protected int durationTicks = 0;
    protected final Map<String, Object> properties = new HashMap<>();

    public Ability() {
        super();
    }

    public Ability(ResourceLocation id) {
        super(id);
    }

    public int getDurationTicks() {
        return this.durationTicks;
    }

    public void setDurationTicks(int durationTicks) {
        this.durationTicks = durationTicks;
    }

    public int durationTicks() {
        return this.durationTicks;
    }

    public Map<String, Object> getProperties() {
        return this.properties;
    }

    public Map<String, Object> properties() {
        return this.properties;
    }

    public static Ability fromJson(JsonObject json) {
        Ability ability = new Ability();
        populateAbilityFromJson(ability, json);
        return ability;
    }

    protected static void populateAbilityFromJson(Ability ability, JsonObject json) {
        if (json.has("id")) {
            ability.setId(ResourceLocation.parse(json.get("id").getAsString()));
        }

        if (json.has("duration")) {
            ability.setDurationTicks(json.get("duration").getAsInt());
        } else if (json.has("durationTicks")) {
            ability.setDurationTicks(json.get("durationTicks").getAsInt());
        }

        // Store arbitrary properties for procedural scripting access
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            String key = entry.getKey();
            if (!key.equals("id") && !key.equals("duration") && !key.equals("durationTicks") && !key.equals("events")) {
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

