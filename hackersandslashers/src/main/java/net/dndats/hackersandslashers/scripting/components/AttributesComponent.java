package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.ItemScriptableObject;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Component storing attribute modifiers attachable to items, augments, or other scriptable objects.
 */
@HnsComponent(
        value = "attributes",
        targets = {ItemScriptableObject.class},
        scope = PropertyScope.ROOT_ONLY,
        allowDynamicKeys = true
)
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
     * Populates modifier entries from an object map or array of modifier declarations.
     */
    @HnsPostLoad
    public void parseFromElement(JsonElement element) {
        this.modifiers.clear();
        if (element == null || element.isJsonNull()) {
            return;
        }
        if (element.isJsonArray()) {
            for (JsonElement elem : element.getAsJsonArray()) {
                if (elem.isJsonObject()) {
                    ItemScriptableObject.ScriptAttributeModifier mod =
                            ItemScriptableObject.ScriptAttributeModifier.parseFromObject(elem.getAsJsonObject());
                    if (mod != null) {
                        this.modifiers.add(mod);
                    }
                }
            }
        } else if (element.isJsonObject()) {
            JsonObject attrObj = element.getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : attrObj.entrySet()) {
                ItemScriptableObject.ScriptAttributeModifier mod =
                        ItemScriptableObject.ScriptAttributeModifier.parseFromEntry(entry.getKey(), entry.getValue());
                if (mod != null) {
                    this.modifiers.add(mod);
                }
            }
        }
    }
}
