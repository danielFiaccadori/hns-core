package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

/**
 * Component holding optional visual presentation overrides for an augment ({@link RuneDefinition}).
 */
@HnsComponent(
        value = "augment_visuals",
        targets = {RuneDefinition.class},
        rootLevel = true,
        scope = PropertyScope.ROOT_ONLY
)
public class AugmentVisualsComponent implements ScriptComponent {

    @HnsProperty("item_texture")
    private String itemTexture;
    @HnsProperty("rune_tooltip_name_decorator")
    private String runeTooltipNameDecorator;

    public AugmentVisualsComponent() {
    }

    public AugmentVisualsComponent(String itemTexture, String runeTooltipNameDecorator) {
        this.itemTexture = itemTexture;
        this.runeTooltipNameDecorator = runeTooltipNameDecorator;
    }

    @Override
    public String getComponentId() {
        return "augment_visuals";
    }

    public String getItemTexture() {
        return this.itemTexture;
    }

    public String getRuneTooltipNameDecorator() {
        return this.runeTooltipNameDecorator;
    }

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof RuneDefinition def) {
            def.setItemTexture(this.itemTexture);
            def.setRuneTooltipNameDecorator(this.runeTooltipNameDecorator);
        }
    }
}

