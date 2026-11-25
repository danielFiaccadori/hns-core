package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hnscript.scripting.components.ScriptComponent;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.MobModifiersOverride;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Component holding custom animation stance overrides for a {@link MobModifiersOverride}.
 */
public class MobStancesComponent implements ScriptComponent {

    private final Map<String, String> stances;

    public MobStancesComponent(Map<String, String> stances) {
        this.stances = stances != null ? new HashMap<>(stances) : new HashMap<>();
    }

    @Override
    public String getComponentId() {
        return "mob_stances";
    }

    public Map<String, String> getStances() {
        return Collections.unmodifiableMap(this.stances);
    }

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof MobModifiersOverride mob) {
            mob.stances.putAll(this.stances);
        }
    }

    /**
     * Parses a {@link MobStancesComponent} from a JSON object mapping stance keys to animation IDs.
     *
     * @param json The stances JSON object.
     * @return The parsed component.
     */
    public static MobStancesComponent fromJson(JsonObject json) {
        Map<String, String> map = new HashMap<>();
        if (json != null) {
            for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
                if (!entry.getValue().isJsonNull() && entry.getValue().isJsonPrimitive()) {
                    map.put(entry.getKey(), entry.getValue().getAsString());
                }
            }
        }
        return new MobStancesComponent(map);
    }
}

