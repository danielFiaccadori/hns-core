package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hnscript.scripting.components.ScriptComponent;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

/**
 * Component holding optional visual presentation overrides for an augment ({@link RuneDefinition}).
 */
public class AugmentVisualsComponent implements ScriptComponent {

    private final String itemTexture;
    private final String runeTooltipNameDecorator;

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

    /**
     * Parses an {@link AugmentVisualsComponent} from root-level loose fields or a nested {@code visuals} object.
     *
     * @param rootJson The root JSON object.
     * @return The parsed component, or null if no augment visual fields are present.
     */
    public static AugmentVisualsComponent fromRootJson(JsonObject rootJson) {
        if (rootJson == null) {
            return null;
        }
        String texture = getOptionalString(rootJson, "item_texture");
        String decorator = getOptionalString(rootJson, "rune_tooltip_name_decorator");
        if (texture == null && decorator == null) {
            return null;
        }
        return new AugmentVisualsComponent(texture, decorator);
    }

    private static String getOptionalString(JsonObject obj, String key) {
        if (!obj.has(key)) {
            return null;
        }
        JsonElement elem = obj.get(key);
        if (elem == null || elem.isJsonNull()) {
            return null;
        }
        return elem.getAsString();
    }
}

