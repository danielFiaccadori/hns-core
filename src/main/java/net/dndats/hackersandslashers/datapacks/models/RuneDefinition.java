package net.dndats.hackersandslashers.datapacks.models;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride.TooltipAbility;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Data model representing a rune definition loaded from datapacks.
 */
public record RuneDefinition(
        ResourceLocation id,
        String name,
        int colorModifier,
        String itemTexture,
        String runeTooltipNameDecorator,
        List<TooltipAbility> tooltipAbilities,
        Map<String, Map<String, JsonObject>> attackEvents
) {

    public RuneDefinition(ResourceLocation id, String name, int colorModifier, String itemTexture, Map<String, Map<String, JsonObject>> attackEvents) {
        this(id, name, colorModifier, itemTexture, null, new ArrayList<>(), attackEvents);
    }

    public RuneDefinition(ResourceLocation id, String name, int colorModifier, Map<String, Map<String, JsonObject>> attackEvents) {
        this(id, name, colorModifier, null, null, new ArrayList<>(), attackEvents);
    }

    public RuneDefinition(ResourceLocation id, String name, int colorModifier) {
        this(id, name, colorModifier, null, null, new ArrayList<>(), new HashMap<>());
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
     * @param id   The identifier of the rune.
     * @param json The JsonObject containing the rune definition.
     * @return The parsed RuneDefinition.
     */
    public static RuneDefinition fromJson(ResourceLocation id, JsonObject json) {
        String name = json.has("name") ? json.get("name").getAsString() : id.getPath();
        int color = 0xFFFFFFFF;
        if (json.has("color_modifier")) {
            color = parseColor(json.get("color_modifier").getAsString());
        }

        String itemTexture = json.has("item_texture") && !json.get("item_texture").isJsonNull()
                ? json.get("item_texture").getAsString()
                : null;

        String runeTooltipNameDecorator = null;
        if (json.has("rune_tooltip_name_decorator") && !json.get("rune_tooltip_name_decorator").isJsonNull()) {
            runeTooltipNameDecorator = json.get("rune_tooltip_name_decorator").getAsString();
        } else if (json.has("runeTooltipNameDecorator") && !json.get("runeTooltipNameDecorator").isJsonNull()) {
            runeTooltipNameDecorator = json.get("runeTooltipNameDecorator").getAsString();
        }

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

        Map<String, Map<String, JsonObject>> attackEvents = new HashMap<>();
        if (json.has("attackEvents") && json.get("attackEvents").isJsonObject()) {
            JsonObject eventsObj = json.getAsJsonObject("attackEvents");
            for (String eventName : eventsObj.keySet()) {
                if (eventsObj.get(eventName).isJsonObject()) {
                    JsonObject actionsObj = eventsObj.getAsJsonObject(eventName);
                    Map<String, JsonObject> actions = new HashMap<>();
                    for (String actionName : actionsObj.keySet()) {
                        if (actionsObj.get(actionName).isJsonObject()) {
                            actions.put(actionName, actionsObj.getAsJsonObject(actionName));
                        }
                    }
                    attackEvents.put(eventName, actions);
                }
            }
        }

        return new RuneDefinition(id, name, color, itemTexture, runeTooltipNameDecorator, tooltipAbilities, attackEvents);
    }

    /**
     * Serializes this definition to a JsonObject.
     *
     * @return The serialized JsonObject.
     */
    public JsonObject toJson() {
        JsonObject json = new JsonObject();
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

        if (!this.attackEvents.isEmpty()) {
            JsonObject eventsObj = new JsonObject();
            for (Map.Entry<String, Map<String, JsonObject>> eventEntry : this.attackEvents.entrySet()) {
                JsonObject actionsObj = new JsonObject();
                for (Map.Entry<String, JsonObject> actionEntry : eventEntry.getValue().entrySet()) {
                    actionsObj.add(actionEntry.getKey(), actionEntry.getValue());
                }
                eventsObj.add(eventEntry.getKey(), actionsObj);
            }
            json.add("attackEvents", eventsObj);
        }

        return json;
    }
}
