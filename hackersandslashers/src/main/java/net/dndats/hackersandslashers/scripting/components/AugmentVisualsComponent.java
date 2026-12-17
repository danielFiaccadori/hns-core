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
        value = "augmentVisuals",
        targets = {RuneDefinition.class},
        rootLevel = true,
        scope = PropertyScope.ROOT_ONLY
)
public class AugmentVisualsComponent implements ScriptComponent {

    @HnsProperty(value = "itemTexture", assetRef = true)
    private String itemTexture;
    @HnsProperty("itemTextureAnimation")
    private RuneDefinition.ItemTextureAnimationConfig itemTextureAnimation;
    @HnsProperty(value = "runeTooltipNameDecorator", assetRef = true)
    private String runeTooltipNameDecorator;

    public AugmentVisualsComponent() {
    }

    public AugmentVisualsComponent(String itemTexture, String runeTooltipNameDecorator) {
        this(itemTexture, null, runeTooltipNameDecorator);
    }

    public AugmentVisualsComponent(String itemTexture, RuneDefinition.ItemTextureAnimationConfig itemTextureAnimation, String runeTooltipNameDecorator) {
        this.itemTexture = itemTexture;
        this.itemTextureAnimation = itemTextureAnimation;
        this.runeTooltipNameDecorator = runeTooltipNameDecorator;
    }

    @Override
    public String getComponentId() {
        return "augmentVisuals";
    }

    public String getItemTexture() {
        return this.itemTexture;
    }

    public RuneDefinition.ItemTextureAnimationConfig getItemTextureAnimation() {
        return this.itemTextureAnimation;
    }

    public String getRuneTooltipNameDecorator() {
        return this.runeTooltipNameDecorator;
    }

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof RuneDefinition def) {
            def.setItemTexture(this.itemTexture);
            def.setItemTextureAnimation(this.itemTextureAnimation);
            def.setRuneTooltipNameDecorator(this.runeTooltipNameDecorator);
        }
    }
}

