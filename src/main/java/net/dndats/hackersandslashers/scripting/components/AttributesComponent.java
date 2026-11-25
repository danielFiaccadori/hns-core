package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hnscript.scripting.components.ScriptComponent;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.ItemScriptableObject;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Component storing attribute modifiers attachable to items, augments, or other scriptable objects.
 */
public class AttributesComponent implements ScriptComponent {

    private final List<ItemScriptableObject.ScriptAttributeModifier> modifiers;

    public AttributesComponent() {
        this.modifiers = new ArrayList<>();
    }

    public AttributesComponent(List<ItemScriptableObject.ScriptAttributeModifier> modifiers) {
        this.modifiers = modifiers != null ? new ArrayList<>(modifiers) : new ArrayList<>();
    }

    @Override
    public String getComponentId() {
        return "attributes";
    }

    public List<ItemScriptableObject.ScriptAttributeModifier> getModifiers() {
        return this.modifiers;
    }

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof ItemScriptableObject itemObj) {
            for (ItemScriptableObject.ScriptAttributeModifier mod : this.modifiers) {
                boolean exists = itemObj.attributes.stream().anyMatch(existing ->
                        existing.attribute.equals(mod.attribute)
                                && existing.slot == mod.slot
                                && existing.operation == mod.operation);
                if (!exists) {
                    itemObj.attributes.add(mod);
                }
            }
        }
    }

    /**
     * Parses an {@link AttributesComponent} from an object map or array of modifier entries.
     *
     * @param element The JSON element representing attributes.
     * @return The parsed component instance.
     */
    public static AttributesComponent fromJson(JsonElement element) {
        List<ItemScriptableObject.ScriptAttributeModifier> mods = new ArrayList<>();
        if (element == null || element.isJsonNull()) {
            return new AttributesComponent(mods);
        }

        if (element.isJsonArray()) {
            for (JsonElement elem : element.getAsJsonArray()) {
                if (elem.isJsonObject()) {
                    ItemScriptableObject.ScriptAttributeModifier mod =
                            ItemScriptableObject.ScriptAttributeModifier.fromJson(elem.getAsJsonObject());
                    if (mod != null) {
                        mods.add(mod);
                    }
                }
            }
        } else if (element.isJsonObject()) {
            JsonObject attrObj = element.getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : attrObj.entrySet()) {
                ItemScriptableObject.ScriptAttributeModifier mod =
                        ItemScriptableObject.ScriptAttributeModifier.fromJson(entry.getKey(), entry.getValue());
                if (mod != null) {
                    mods.add(mod);
                }
            }
        }

        return new AttributesComponent(mods);
    }
}
