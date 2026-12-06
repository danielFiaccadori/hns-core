package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

import java.util.List;

/**
 * Component holding item scale overrides and 3D rendering offset values.
 */
@HnsComponent(
        value = "visualTransform",
        targets = {CombatItem.class},
        rootLevel = true,
        scope = PropertyScope.ROOT_ONLY
)
public class VisualTransformComponent implements ScriptComponent {

    @HnsProperty("scale")
    private List<Float> scale;
    @HnsProperty("offset")
    private List<Float> offset;

    public VisualTransformComponent() {
    }

    public VisualTransformComponent(List<Float> scale, List<Float> offset) {
        this.scale = scale;
        this.offset = offset;
    }

    @Override
    public String getComponentId() {
        return "visualTransform";
    }

    public List<Float> getScale() {
        return this.scale;
    }

    public List<Float> getOffset() {
        return this.offset;
    }

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof CombatItem item) {
            item.scale = this.scale;
            item.offset = this.offset;
        }
    }
}

