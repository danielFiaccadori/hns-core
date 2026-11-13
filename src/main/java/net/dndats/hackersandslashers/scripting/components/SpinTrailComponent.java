package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.ScriptableObject;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponTrailOverride;

/**
 * Component storing weapon spin or motion trail overrides.
 */
public class SpinTrailComponent implements ScriptComponent {

    private final WeaponTrailOverride spinTrail;

    public SpinTrailComponent(WeaponTrailOverride spinTrail) {
        this.spinTrail = spinTrail;
    }

    @Override
    public String getComponentId() {
        return "spinTrail";
    }

    public WeaponTrailOverride getSpinTrail() {
        return this.spinTrail;
    }

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof CombatItem item) {
            item.spinTrail = this.spinTrail;
        }
    }

    /**
     * Parses a {@link SpinTrailComponent} from a JSON string or object element.
     *
     * @param element The JSON element.
     * @return The parsed component, or null if invalid.
     */
    public static SpinTrailComponent fromJson(JsonElement element) {
        WeaponTrailOverride override = WeaponTrailOverride.fromJson(element);
        return override != null ? new SpinTrailComponent(override) : null;
    }
}

