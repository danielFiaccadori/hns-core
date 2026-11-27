package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

/**
 * Component encapsulating progression scaling multipliers for combat items and fight styles.
 */
@HnsComponent(
        value = "progressionScaling",
        aliases = {"progression_scaling"},
        targets = {CombatItem.class, FightStyle.class},
        scope = PropertyScope.ROOT_ONLY
)
public class ProgressionScalingComponent implements ScriptComponent {

    private CombatItem.ProgressionScalingData scalingData;

    public ProgressionScalingComponent() {
        this.scalingData = new CombatItem.ProgressionScalingData();
    }

    public ProgressionScalingComponent(CombatItem.ProgressionScalingData scalingData) {
        this.scalingData = scalingData;
    }

    @HnsPostLoad
    private void onLoad(JsonObject json) {
        this.scalingData = HnsComponentSchema.of(CombatItem.ProgressionScalingData.class).instantiateAndPopulate(json, null);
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
}

