package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hnscript.scripting.components.ScriptComponent;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Component storing arbitrary primitive custom properties defined in ability scripts.
 */
public class AbilityPropertiesComponent implements ScriptComponent {

    private static final Set<String> RESERVED_KEYS = Set.of(
            "setup", "events", "id", "icon", "abilityIcon", "duration", "durationTicks",
            "keybind", "defaultKeybind", "cooldown", "cooldownTicks",
            "requiredStylePoints", "required_style_points",
            "consumeAllStyle", "consume_all_style",
            "freezeEnergyDecay", "freeze_energy_decay"
    );

    private final Map<String, Object> properties;

    public AbilityPropertiesComponent(Map<String, Object> properties) {
        this.properties = properties != null ? new HashMap<>(properties) : new HashMap<>();
    }

    @Override
    public String getComponentId() {
        return "ability_properties";
    }

    public Map<String, Object> getProperties() {
        return Collections.unmodifiableMap(this.properties);
    }

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof Ability ability) {
            ability.getProperties().putAll(this.properties);
        }
    }

    /**
     * Extracts loose primitive custom properties from the root ability JSON object.
     *
     * @param rootJson The root JSON object.
     * @return The parsed component, or null if no custom primitive properties were present.
     */
    public static AbilityPropertiesComponent fromRootJson(JsonObject rootJson) {
        if (rootJson == null) {
            return null;
        }
        Map<String, Object> props = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : rootJson.entrySet()) {
            String key = entry.getKey();
            if (RESERVED_KEYS.contains(key)) {
                continue;
            }
            JsonElement elem = entry.getValue();
            if (elem.isJsonPrimitive()) {
                if (elem.getAsJsonPrimitive().isNumber()) {
                    props.put(key, elem.getAsNumber());
                } else if (elem.getAsJsonPrimitive().isBoolean()) {
                    props.put(key, elem.getAsBoolean());
                } else {
                    props.put(key, elem.getAsString());
                }
            }
        }
        return props.isEmpty() ? null : new AbilityPropertiesComponent(props);
    }
}

