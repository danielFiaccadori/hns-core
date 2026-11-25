package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hnscript.scripting.components.ScriptComponent;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.ItemScriptableObject;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

/**
 * Component encapsulating custom tooltip metadata, lore, category, and ability entries.
 */
public class TooltipComponent implements ScriptComponent {

    private final ItemScriptableObject.TooltipData tooltipData;

    public TooltipComponent(ItemScriptableObject.TooltipData tooltipData) {
        this.tooltipData = tooltipData != null ? tooltipData : new ItemScriptableObject.TooltipData();
    }

    @Override
    public String getComponentId() {
        return "tooltip";
    }

    public ItemScriptableObject.TooltipData getTooltipData() {
        return this.tooltipData;
    }

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof ItemScriptableObject itemObj) {
            itemObj.tooltipData = this.tooltipData;
        }
    }

    /**
     * Parses a {@link TooltipComponent} from root-level loose tooltip fields.
     *
     * @param rootJson The root JSON object.
     * @return The parsed {@link TooltipComponent}, or null if no tooltip properties are present.
     */
    public static TooltipComponent fromRootJson(JsonObject rootJson) {
        if (rootJson == null) {
            return null;
        }

        if (rootJson.has("tooltipData") && rootJson.get("tooltipData").isJsonObject()) {
            return new TooltipComponent(ItemScriptableObject.TooltipData.fromJson(rootJson.getAsJsonObject("tooltipData")));
        }

        boolean hasLooseTooltipFields = rootJson.has("tooltipItemAbilities")
                || rootJson.has("tooltipAbilities")
                || rootJson.has("tooltipItemCategory")
                || rootJson.has("tooltipItemDescription")
                || rootJson.has("tooltipItemLore");

        if (!hasLooseTooltipFields) {
            return null;
        }

        ItemScriptableObject.TooltipData data = new ItemScriptableObject.TooltipData();
        if (rootJson.has("tooltipItemCategory")) {
            data.tooltipItemCategory = rootJson.get("tooltipItemCategory").getAsString();
        }
        if (rootJson.has("tooltipItemDescription")) {
            data.tooltipItemDescription = rootJson.get("tooltipItemDescription").getAsString();
        }
        if (rootJson.has("tooltipItemLore")) {
            data.tooltipItemLore = rootJson.get("tooltipItemLore").getAsString();
        }

        JsonArray arr = null;
        if (rootJson.has("tooltipItemAbilities") && rootJson.get("tooltipItemAbilities").isJsonArray()) {
            arr = rootJson.getAsJsonArray("tooltipItemAbilities");
        } else if (rootJson.has("tooltipAbilities") && rootJson.get("tooltipAbilities").isJsonArray()) {
            arr = rootJson.getAsJsonArray("tooltipAbilities");
        }

        if (arr != null) {
            for (JsonElement elem : arr) {
                if (elem.isJsonObject()) {
                    data.tooltipItemAbilities.add(ItemScriptableObject.TooltipAbility.fromJson(elem.getAsJsonObject()));
                }
            }
        }

        return new TooltipComponent(data);
    }
}

