package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hnscript.scripting.components.ScriptComponent;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Component holding item scale overrides and 3D rendering offset values.
 */
public class VisualTransformComponent implements ScriptComponent {

    private final List<Float> scaleOverride;
    private final Float offsetX;
    private final Float offsetY;
    private final Float offsetZ;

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

    /**
     * Parses a {@link VisualTransformComponent} from root-level transform fields.
     *
     * @param rootJson The root JSON object.
     * @return The parsed component, or null if no transform fields exist.
     */
    public static VisualTransformComponent fromRootJson(JsonObject rootJson) {
        if (rootJson == null) {
            return null;
        }

        boolean hasTransform = rootJson.has("scale_override")
                || rootJson.has("offset_x")
                || rootJson.has("offset_y")
                || rootJson.has("offset_z");

        if (!hasTransform) {
            return null;
        }

        List<Float> scaleOverride = null;
        if (rootJson.has("scale_override")) {
            JsonElement scaleElement = rootJson.get("scale_override");
            if (scaleElement.isJsonArray()) {
                scaleOverride = new ArrayList<>();
                for (JsonElement e : scaleElement.getAsJsonArray()) {
                    scaleOverride.add(e.getAsFloat());
                }
            } else if (scaleElement.isJsonPrimitive()) {
                scaleOverride = List.of(scaleElement.getAsFloat());
            }
        }

        Float offsetX = rootJson.has("offset_x") ? rootJson.get("offset_x").getAsFloat() : null;
        Float offsetY = rootJson.has("offset_y") ? rootJson.get("offset_y").getAsFloat() : null;
        Float offsetZ = rootJson.has("offset_z") ? rootJson.get("offset_z").getAsFloat() : null;

        return new VisualTransformComponent(scaleOverride, offsetX, offsetY, offsetZ);
    }
}

