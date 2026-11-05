package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.enums.AugmentType;
import net.dndats.hackersandslashers.scripting.enums.ItemCategory;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Data model representing an augment (rune, fragment, or soul gem) definition loaded from datapacks.
 * Extends ItemScriptableObject to share attributes, tooltip metadata, and combat events.
 */
public class RuneDefinition extends ItemScriptableObject {

    private AugmentType augmentType = AugmentType.RUNE;
    private String name;
    private int colorModifier = 0xFFFFFFFF;
    private String itemTexture;
    private String runeTooltipNameDecorator;

    public RuneDefinition() {
        super();
        this.itemCategory = ItemCategory.TOOL;
    }

    public RuneDefinition(
            ResourceLocation id,
            AugmentType augmentType,
            String name,
            int colorModifier,
            String itemTexture,
            String runeTooltipNameDecorator,
            List<TooltipAbility> tooltipAbilities,
            List<ScriptAttributeModifier> attributes,
            Map<String, Map<String, JsonObject>> events
    ) {
        super(id);
        this.itemCategory = ItemCategory.TOOL;
        this.augmentType = augmentType != null ? augmentType : AugmentType.RUNE;
        this.name = name;
        this.colorModifier = colorModifier;
        this.itemTexture = itemTexture;
        this.runeTooltipNameDecorator = runeTooltipNameDecorator;

        if (tooltipAbilities != null && !tooltipAbilities.isEmpty()) {
            this.tooltipData = new TooltipData();
            this.tooltipData.tooltipItemAbilities.addAll(tooltipAbilities);
        }

        if (attributes != null) {
            this.attributes.addAll(attributes);
        }

        if (events != null) {
            this.events.putAll(events);
        }
    }

    public RuneDefinition(
            ResourceLocation id,
            String name,
            int colorModifier,
            String itemTexture,
            String runeTooltipNameDecorator,
            List<TooltipAbility> tooltipAbilities,
            Map<String, Map<String, JsonObject>> events
    ) {
        this(id, AugmentType.RUNE, name, colorModifier, itemTexture, runeTooltipNameDecorator, tooltipAbilities, new ArrayList<>(), events);
    }

    public RuneDefinition(ResourceLocation id, String name, int colorModifier, String itemTexture, Map<String, Map<String, JsonObject>> events) {
        this(id, AugmentType.RUNE, name, colorModifier, itemTexture, null, new ArrayList<>(), new ArrayList<>(), events);
    }

    public RuneDefinition(ResourceLocation id, String name, int colorModifier, Map<String, Map<String, JsonObject>> events) {
        this(id, AugmentType.RUNE, name, colorModifier, null, null, new ArrayList<>(), new ArrayList<>(), events);
    }

    public RuneDefinition(ResourceLocation id, String name, int colorModifier) {
        this(id, AugmentType.RUNE, name, colorModifier, null, null, new ArrayList<>(), new ArrayList<>(), new HashMap<>());
    }

    /**
     * Gets the augment type (RUNE, FRAGMENT, SOUL_GEM).
     *
     * @return The augment type.
     */
    public AugmentType getAugmentType() {
        return this.augmentType;
    }

    /**
     * Record-style getter for augment type.
     *
     * @return The augment type.
     */
    public AugmentType augmentType() {
        return this.augmentType;
    }

    /**
     * Sets the augment type.
     *
     * @param augmentType The augment type.
     */
    public void setAugmentType(AugmentType augmentType) {
        this.augmentType = augmentType;
    }

    /**
     * Gets the display name of this augment.
     *
     * @return The name string.
     */
    public String getName() {
        return this.name;
    }

    /**
     * Record-style getter for display name.
     *
     * @return The name string.
     */
    public String name() {
        return this.name;
    }

    /**
     * Sets the display name.
     *
     * @param name The name string.
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * Gets the ARGB color modifier integer.
     *
     * @return ARGB integer color.
     */
    public int getColorModifier() {
        return this.colorModifier;
    }

    /**
     * Record-style getter for color modifier.
     *
     * @return ARGB integer color.
     */
    public int colorModifier() {
        return this.colorModifier;
    }

    /**
     * Sets the ARGB color modifier.
     *
     * @param colorModifier ARGB integer color.
     */
    public void setColorModifier(int colorModifier) {
        this.colorModifier = colorModifier;
    }

    /**
     * Gets the custom item texture path override.
     *
     * @return Texture resource path, or null if default.
     */
    public String getItemTexture() {
        return this.itemTexture;
    }

    /**
     * Record-style getter for item texture.
     *
     * @return Texture resource path, or null if default.
     */
    public String itemTexture() {
        return this.itemTexture;
    }

    /**
     * Sets the custom item texture path.
     *
     * @param itemTexture Texture resource path.
     */
    public void setItemTexture(String itemTexture) {
        this.itemTexture = itemTexture;
    }

    /**
     * Gets the tooltip flourish/decorator icon path.
     *
     * @return Decorator texture path, or null if default.
     */
    public String getRuneTooltipNameDecorator() {
        return this.runeTooltipNameDecorator;
    }

    /**
     * Record-style getter for tooltip decorator icon path.
     *
     * @return Decorator texture path, or null if default.
     */
    public String runeTooltipNameDecorator() {
        return this.runeTooltipNameDecorator;
    }

    /**
     * Sets the tooltip decorator icon path.
     *
     * @param runeTooltipNameDecorator Decorator texture path.
     */
    public void setRuneTooltipNameDecorator(String runeTooltipNameDecorator) {
        this.runeTooltipNameDecorator = runeTooltipNameDecorator;
    }

    /**
     * Parses a hexadecimal color string into an ARGB integer.
     *
     * @param hex The hex color string.
     * @return The parsed ARGB integer color, or opaque white if invalid.
     */
    public static int parseColor(String hex) {
        if (hex == null || hex.isEmpty()) {
            return 0xFFFFFFFF;
        }
        if (hex.startsWith("#")) {
            hex = hex.substring(1);
        }
        try {
            long val = Long.parseLong(hex, 16);
            if (hex.length() <= 6) {
                return (int) (0xFF000000L | val);
            }
            return (int) val;
        } catch (NumberFormatException e) {
            return 0xFFFFFFFF;
        }
    }

    /**
     * Deserializes a RuneDefinition from a JsonObject.
     *
     * @param id   The identifier of the augment.
     * @param json The JsonObject containing augment properties.
     * @return A newly constructed RuneDefinition instance.
     */
    public static RuneDefinition fromJson(ResourceLocation id, JsonObject json) {
        RuneDefinition def = new RuneDefinition();
        def.setId(id);

        if (json.has("type") && !json.get("type").isJsonNull()) {
            def.augmentType = AugmentType.fromString(json.get("type").getAsString());
        } else {
            def.augmentType = AugmentType.RUNE;
        }

        def.name = json.has("name") ? json.get("name").getAsString() : (id != null ? id.getPath() : "augment");
        def.colorModifier = json.has("color_modifier") ? parseColor(json.get("color_modifier").getAsString()) : 0xFFFFFFFF;
        def.itemTexture = json.has("item_texture") ? json.get("item_texture").getAsString() : null;
        def.runeTooltipNameDecorator = json.has("rune_tooltip_name_decorator")
                ? json.get("rune_tooltip_name_decorator").getAsString()
                : null;

        def.parseTooltipFromJson(json);
        def.parseAttributesFromJson(json);
        def.parseEventsFromJson(json);

        return def;
    }

    /**
     * Serializes this definition to a JsonObject.
     *
     * @return The serialized JsonObject.
     */
    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("type", this.augmentType != null ? this.augmentType.name() : AugmentType.RUNE.name());
        json.addProperty("name", this.name);
        json.addProperty("color_modifier", String.format("#%06X", (0xFFFFFF & this.colorModifier)));

        if (this.itemTexture != null) {
            json.addProperty("item_texture", this.itemTexture);
        }

        if (this.runeTooltipNameDecorator != null) {
            json.addProperty("rune_tooltip_name_decorator", this.runeTooltipNameDecorator);
        }

        List<TooltipAbility> abilities = tooltipAbilities();
        if (!abilities.isEmpty()) {
            JsonArray abilitiesArr = new JsonArray();
            for (TooltipAbility ability : abilities) {
                JsonObject abilityObj = new JsonObject();
                if (ability.abilityTitle != null) {
                    abilityObj.addProperty("abilityTitle", ability.abilityTitle);
                }
                if (ability.abilityDescription != null) {
                    abilityObj.addProperty("abilityDescription", ability.abilityDescription);
                }
                abilitiesArr.add(abilityObj);
            }
            json.add("tooltipItemAbilities", abilitiesArr);
        }

        if (!this.attributes.isEmpty()) {
            JsonArray attrArr = new JsonArray();
            for (ScriptAttributeModifier mod : this.attributes) {
                if (mod.attribute != null) {
                    JsonObject modObj = new JsonObject();
                    modObj.addProperty("attribute", mod.attribute.toString());
                    modObj.addProperty("amount", mod.amount);
                    modObj.addProperty("operation", mod.operation.getSerializedName());
                    if (mod.slot != null) {
                        modObj.addProperty("slot", mod.slot.getSerializedName());
                    }
                    attrArr.add(modObj);
                }
            }
            json.add("attributes", attrArr);
        }

        if (!this.events.isEmpty()) {
            JsonObject eventsObj = new JsonObject();
            for (Map.Entry<String, Map<String, JsonObject>> eventEntry : this.events.entrySet()) {
                JsonObject actionsObj = new JsonObject();
                for (Map.Entry<String, JsonObject> actionEntry : eventEntry.getValue().entrySet()) {
                    actionsObj.add(actionEntry.getKey(), actionEntry.getValue());
                }
                eventsObj.add(eventEntry.getKey(), actionsObj);
            }
            json.add("events", eventsObj);
        }

        return json;
    }
}
