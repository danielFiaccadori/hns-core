package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Component storing arbitrary primitive custom properties defined in ability scripts.
 */
@HnsComponent(
        value = "ability_properties",
        targets = {Ability.class},
        rootLevel = true,
        scope = PropertyScope.ROOT_ONLY
)
public class AbilityPropertiesComponent implements ScriptComponent {

    private static final Set<String> RESERVED_KEYS = Set.of(
            "setup", "events", "id", "icon", "abilityIcon", "duration", "durationTicks",
            "keybind", "defaultKeybind", "cooldown", "cooldownTicks",
            "requiredStylePoints", "required_style_points",
            "consumeAllStyle", "consume_all_style",
            "freezeEnergyDecay", "freeze_energy_decay"
    );

    private final Map<String, Object> properties;

    public AbilityPropertiesComponent() {
        this.properties = new HashMap<>();
    }

    public AbilityPropertiesComponent(Map<String, Object> properties) {
        this.properties = properties != null ? new HashMap<>(properties) : new HashMap<>();
    }

    @HnsPostLoad
    private void parseFromRoot(JsonObject rootJson) {
        this.properties.clear();
        if (rootJson == null) {
            return;
        }
        for (Map.Entry<String, JsonElement> entry : rootJson.entrySet()) {
            String key = entry.getKey();
            if (RESERVED_KEYS.contains(key)) {
                continue;
            }
            JsonElement elem = entry.getValue();
            if (elem.isJsonPrimitive()) {
                if (elem.getAsJsonPrimitive().isNumber()) {
                    this.properties.put(key, elem.getAsNumber());
                } else if (elem.getAsJsonPrimitive().isBoolean()) {
                    this.properties.put(key, elem.getAsBoolean());
                } else {
                    this.properties.put(key, elem.getAsString());
                }
            }
        }
    }

    @Override
    public boolean isEmptyComponent() {
        return this.properties.isEmpty();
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
}

