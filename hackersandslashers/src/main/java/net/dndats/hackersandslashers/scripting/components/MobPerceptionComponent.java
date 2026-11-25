package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hnscript.scripting.components.ScriptComponent;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.MobModifiersOverride;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

/**
 * Component encapsulating mob AI perception overrides (sight, hearing, FOV, search behavior).
 */
public class MobPerceptionComponent implements ScriptComponent {

    private final MobModifiersOverride.PerceptionConfig perception;

    public MobPerceptionComponent(MobModifiersOverride.PerceptionConfig perception) {
        this.perception = perception != null ? perception : new MobModifiersOverride.PerceptionConfig();
    }

    @Override
    public String getComponentId() {
        return "perception";
    }

    public MobModifiersOverride.PerceptionConfig getPerception() {
        return this.perception;
    }

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof MobModifiersOverride mob) {
            mob.perception = this.perception;
        }
    }

    /**
     * Parses a {@link MobPerceptionComponent} from a JSON object.
     *
     * @param json The perception JSON object.
     * @return The parsed component.
     */
    public static MobPerceptionComponent fromJson(JsonObject json) {
        return new MobPerceptionComponent(MobModifiersOverride.PerceptionConfig.fromJson(json));
    }
}

