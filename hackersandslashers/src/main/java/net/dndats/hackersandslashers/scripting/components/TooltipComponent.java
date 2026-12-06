package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.ItemScriptableObject;
import net.dndats.hackersandslashers.scripting.script_classes.TooltipEntry;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Component encapsulating custom tooltip metadata, lore, category, and ability entries.
 * Supports {@code tooltip { category, description, lore, abilities }} blocks.
 */
@HnsComponent(
        value = "tooltip",
        targets = {ItemScriptableObject.class},
        rootLevel = true,
        scope = PropertyScope.ROOT_ONLY,
        presenceKeys = { "tooltip" }
)
public class TooltipComponent implements ScriptComponent {

    private ItemScriptableObject.TooltipData tooltipData;

    public TooltipComponent() {
        this.tooltipData = new ItemScriptableObject.TooltipData();
    }

    public TooltipComponent(ItemScriptableObject.TooltipData tooltipData) {
        this.tooltipData = tooltipData != null ? tooltipData : new ItemScriptableObject.TooltipData();
    }

    @HnsPostLoad
    private void buildTooltipData(@Nullable JsonObject rootJson) {
        ItemScriptableObject.TooltipData data = new ItemScriptableObject.TooltipData();
        JsonObject block = findTooltipBlock(rootJson);
        if (block != null) {
            ItemScriptableObject.TooltipData nested = HnsComponentSchema
                    .of(ItemScriptableObject.TooltipData.class)
                    .instantiateAndPopulate(block, null);
            if (nested.tooltipItemCategory != null) {
                data.tooltipItemCategory = nested.tooltipItemCategory;
            }
            if (nested.tooltipItemDescription != null) {
                data.tooltipItemDescription = nested.tooltipItemDescription;
            }
            if (nested.tooltipItemLore != null) {
                data.tooltipItemLore = nested.tooltipItemLore;
            }
            if (nested.tooltipItemAbilities != null && !nested.tooltipItemAbilities.isEmpty()) {
                data.tooltipItemAbilities = new ArrayList<>(nested.tooltipItemAbilities);
            }
        }
        this.tooltipData = data;
    }

    @Nullable
    private static JsonObject findTooltipBlock(@Nullable JsonObject rootJson) {
        if (rootJson == null) {
            return null;
        }
        if (rootJson.has("tooltip") && rootJson.get("tooltip").isJsonObject()) {
            return rootJson.getAsJsonObject("tooltip");
        }
        return null;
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
}

