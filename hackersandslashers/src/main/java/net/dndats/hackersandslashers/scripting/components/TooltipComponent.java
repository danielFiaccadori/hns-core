package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hackersandslashers.scripting.script_classes.ItemScriptableObject;
import net.dndats.hackersandslashers.scripting.script_classes.TooltipEntry;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Component encapsulating custom tooltip metadata, lore, category, and ability entries.
 */
@HnsComponent(
        value = "tooltipData",
        aliases = {"tooltip"},
        targets = {ItemScriptableObject.class},
        rootLevel = true,
        scope = PropertyScope.ROOT_ONLY
)
public class TooltipComponent implements ScriptComponent {

    @HnsProperty("tooltipItemCategory")
    private String tooltipItemCategory;
    @HnsProperty("tooltipItemDescription")
    private String tooltipItemDescription;
    @HnsProperty("tooltipItemLore")
    private String tooltipItemLore;
    @HnsProperty(value = "tooltipItemAbilities", aliases = {"tooltipAbilities", "descriptions"})
    private List<TooltipEntry> tooltipItemAbilities = new ArrayList<>();

    private ItemScriptableObject.TooltipData tooltipData;

    public TooltipComponent() {
        this.tooltipData = new ItemScriptableObject.TooltipData();
    }

    public TooltipComponent(ItemScriptableObject.TooltipData tooltipData) {
        this.tooltipData = tooltipData != null ? tooltipData : new ItemScriptableObject.TooltipData();
        this.tooltipItemCategory = this.tooltipData.tooltipItemCategory;
        this.tooltipItemDescription = this.tooltipData.tooltipItemDescription;
        this.tooltipItemLore = this.tooltipData.tooltipItemLore;
        this.tooltipItemAbilities = this.tooltipData.tooltipItemAbilities != null
                ? this.tooltipData.tooltipItemAbilities
                : new ArrayList<>();
    }

    @HnsPostLoad
    private void buildTooltipData() {
        ItemScriptableObject.TooltipData data = new ItemScriptableObject.TooltipData();
        data.tooltipItemCategory = this.tooltipItemCategory;
        data.tooltipItemDescription = this.tooltipItemDescription;
        data.tooltipItemLore = this.tooltipItemLore;
        data.tooltipItemAbilities = this.tooltipItemAbilities != null
                ? new ArrayList<>(this.tooltipItemAbilities)
                : new ArrayList<>();
        this.tooltipData = data;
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

