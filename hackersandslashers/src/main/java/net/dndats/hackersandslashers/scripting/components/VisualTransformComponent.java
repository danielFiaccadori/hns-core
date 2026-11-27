package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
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
        value = "visual_transform",
        targets = {CombatItem.class, FightStyle.class},
        rootLevel = true,
        scope = PropertyScope.ROOT_ONLY
)
public class VisualTransformComponent implements ScriptComponent {

    @HnsProperty("scale_override")
    private List<Float> scaleOverride;
    @HnsProperty("offset_x")
    private Float offsetX;
    @HnsProperty("offset_y")
    private Float offsetY;
    @HnsProperty("offset_z")
    private Float offsetZ;

    public VisualTransformComponent() {
    }

    public VisualTransformComponent(List<Float> scaleOverride, Float offsetX, Float offsetY, Float offsetZ) {
        this.scaleOverride = scaleOverride;
        this.offsetX = offsetX;
        this.offsetY = offsetY;
        this.offsetZ = offsetZ;
    }

    @Override
    public String getComponentId() {
        return "visual_transform";
    }

    public List<Float> getScaleOverride() {
        return this.scaleOverride;
    }

    public Float getOffsetX() {
        return this.offsetX;
    }

    public Float getOffsetY() {
        return this.offsetY;
    }

    public Float getOffsetZ() {
        return this.offsetZ;
    }

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof CombatItem item) {
            item.scale_override = this.scaleOverride;
            item.offset_x = this.offsetX;
            item.offset_y = this.offsetY;
            item.offset_z = this.offsetZ;
        }
    }
}

