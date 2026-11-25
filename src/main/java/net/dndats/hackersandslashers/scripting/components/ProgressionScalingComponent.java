package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hnscript.scripting.components.ScriptComponent;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

/**
 * Component encapsulating progression scaling multipliers for combat items and fight styles.
 */
public class ProgressionScalingComponent implements ScriptComponent {

    private final CombatItem.ProgressionScalingData scalingData;

    public ProgressionScalingComponent(CombatItem.ProgressionScalingData scalingData) {
        this.scalingData = scalingData;
    }

    @Override
    public String getComponentId() {
        return "progressionScaling";
    }

    public CombatItem.ProgressionScalingData getScalingData() {
        return this.scalingData;
    }

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof CombatItem item) {
            item.progressionScaling = this.scalingData;
        }
    }

    /**
     * Parses a {@link ProgressionScalingComponent} from a JSON object.
     *
     * @param json The {@code progressionScaling} JSON object.
     * @return The parsed component.
     */
    public static ProgressionScalingComponent fromJson(JsonObject json) {
        return new ProgressionScalingComponent(CombatItem.ProgressionScalingData.fromJson(json));
    }
}

