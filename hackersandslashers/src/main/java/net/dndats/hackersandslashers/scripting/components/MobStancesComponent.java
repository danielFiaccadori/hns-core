package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.MobModifiersOverride;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Component holding custom animation stance overrides for a {@link MobModifiersOverride}.
 */
@HnsComponent(
        value = "stances",
        targets = {MobModifiersOverride.class},
        scope = PropertyScope.ROOT_ONLY,
        allowDynamicKeys = true
)
public class MobStancesComponent implements ScriptComponent {

    private final Map<String, String> stances;

    public MobStancesComponent() {
        this.stances = new HashMap<>();
    }

    public MobStancesComponent(Map<String, String> stances) {
        this.stances = stances != null ? new HashMap<>(stances) : new HashMap<>();
    }

    @HnsPostLoad
    private void onLoad(JsonObject json) {
        this.stances.clear();
        if (json != null) {
            for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
                if (!entry.getValue().isJsonNull() && entry.getValue().isJsonPrimitive()) {
                    this.stances.put(entry.getKey(), entry.getValue().getAsString());
                }
            }
        }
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
}

