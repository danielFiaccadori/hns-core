package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.enums.AugmentType;
import net.dndats.hackersandslashers.scripting.script_classes.CombatScript.PresetAttributeModifier;
import net.dndats.hackersandslashers.scripting.script_classes.CombatScript.TooltipAbility;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Data model representing an augment (rune or fragment) definition loaded from datapacks.
 */
public record RuneDefinition(
        ResourceLocation id,
        AugmentType augmentType,
        String name,
        int colorModifier,
        String itemTexture,
        String runeTooltipNameDecorator,
        List<TooltipAbility> tooltipAbilities,
        List<PresetAttributeModifier> attributes,
        Map<String, Map<String, JsonObject>> events
) {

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
        AugmentType type = json.has("type") && !json.get("type").isJsonNull()
                ? AugmentType.fromString(json.get("type").getAsString())
                : AugmentType.RUNE;

        String name = json.has("name") ? json.get("name").getAsString() : id.getPath();
        int color = json.has("color_modifier") ? parseColor(json.get("color_modifier").getAsString()) : 0xFFFFFFFF;
        String itemTexture = json.has("item_texture") ? json.get("item_texture").getAsString() : null;
        String runeTooltipNameDecorator = json.has("rune_tooltip_name_decorator")
                ? json.get("rune_tooltip_name_decorator").getAsString()
                : null;

        List<TooltipAbility> tooltipAbilities = new ArrayList<>();
        if (json.has("tooltipItemAbilities") && json.get("tooltipItemAbilities").isJsonArray()) {
            for (JsonElement elem : json.getAsJsonArray("tooltipItemAbilities")) {
                if (elem.isJsonObject()) {
                    tooltipAbilities.add(TooltipAbility.fromJson(elem.getAsJsonObject()));
                }
            }
        } else if (json.has("tooltipAbilities") && json.get("tooltipAbilities").isJsonArray()) {
            for (JsonElement elem : json.getAsJsonArray("tooltipAbilities")) {
                if (elem.isJsonObject()) {
                    tooltipAbilities.add(TooltipAbility.fromJson(elem.getAsJsonObject()));
                }
            }
        }

        List<PresetAttributeModifier> attributes = new ArrayList<>();
        if (json.has("attributes")) {
            JsonElement attrElem = json.get("attributes");
            if (attrElem.isJsonArray()) {
                for (JsonElement elem : attrElem.getAsJsonArray()) {
                    if (elem.isJsonObject()) {
                        PresetAttributeModifier mod = PresetAttributeModifier.fromJson(elem.getAsJsonObject());
                        if (mod != null) {
                            attributes.add(mod);
                        }
                    }
                }
            } else if (attrElem.isJsonObject()) {
                JsonObject attrObj = attrElem.getAsJsonObject();
                for (Map.Entry<String, JsonElement> entry : attrObj.entrySet()) {
                    PresetAttributeModifier mod = PresetAttributeModifier.fromJson(entry.getKey(), entry.getValue());
                    if (mod != null) {
                        attributes.add(mod);
                    }
                }
            }
        }

        Map<String, Map<String, JsonObject>> events = new HashMap<>();
        if (json.has("events") && json.get("events").isJsonObject()) {
            JsonObject eventsObj = json.getAsJsonObject("events");
            for (String eventName : eventsObj.keySet()) {
                if (eventsObj.get(eventName).isJsonObject()) {
                    JsonObject actionsObj = eventsObj.getAsJsonObject(eventName);
                    Map<String, JsonObject> actions = new HashMap<>();
                    for (String actionName : actionsObj.keySet()) {
                        if (actionsObj.get(actionName).isJsonObject()) {
                            actions.put(actionName, actionsObj.getAsJsonObject(actionName));
                        }
                    }
                    events.put(eventName, actions);
                }
            }
        }

        return new RuneDefinition(id, type, name, color, itemTexture, runeTooltipNameDecorator, tooltipAbilities, attributes, events);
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

        if (this.tooltipAbilities != null && !this.tooltipAbilities.isEmpty()) {
            JsonArray abilitiesArr = new JsonArray();
            for (TooltipAbility ability : this.tooltipAbilities) {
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

        if (this.attributes != null && !this.attributes.isEmpty()) {
            JsonArray attrArr = new JsonArray();
            for (PresetAttributeModifier mod : this.attributes) {
                if (mod.attribute != null) {
                    JsonObject modObj = new JsonObject();
                    modObj.addProperty("attribute", mod.attribute.toString());
                    modObj.addProperty("amount", mod.amount);
                    modObj.addProperty("operation", mod.operation.getSerializedName());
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
