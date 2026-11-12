package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.enums.WeaponCategory;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * Data model representing a combat fight style loaded from datapacks.
 * Overrides player stances and combo movesets when specific trigger items or tags are wielded.
 */
public class FightStyle extends ScriptableObject {

    public List<String> triggerItems = new ArrayList<>();
    public int priority = 0;
    public StancesData stances;
    public MovesetData moveset;
    public WeaponCategory weaponCategory = null;
    public WeaponHandedness handedness = null;
    public String weaponStyle = null;
    public ResourceLocation ultimateId = null;

    public FightStyle() {
        super();
    }

    /**
     * Deserializes a FightStyle from a JsonObject.
     *
     * @param json The JsonObject containing style configuration.
     * @return The parsed FightStyle instance.
     */
    public static FightStyle fromJson(JsonObject json) {
        FightStyle style = new FightStyle();
        if (json.has("trigger_items")) {
            json.getAsJsonArray("trigger_items").forEach(e -> style.triggerItems.add(e.getAsString()));
        }
        if (json.has("priority")) {
            style.priority = json.get("priority").getAsInt();
        }
        if (json.has("stances")) {
            style.stances = StancesData.fromJson(json.getAsJsonObject("stances"));
        }
        if (json.has("moveset")) {
            style.moveset = MovesetData.fromJson(json.getAsJsonObject("moveset"));
        }
        if (json.has("weaponCategory")) {
            try {
                style.weaponCategory = WeaponCategory.valueOf(json.get("weaponCategory").getAsString().toUpperCase());
            } catch (Exception ignored) {}
        }
        if (json.has("handedness")) {
            try {
                style.handedness = WeaponHandedness.valueOf(json.get("handedness").getAsString().toUpperCase());
            } catch (Exception ignored) {}
        }
        if (json.has("weaponStyle")) {
            style.weaponStyle = json.get("weaponStyle").getAsString().trim();
        }
        if (json.has("ultimate")) {
            style.ultimateId = ResourceLocation.tryParse(json.get("ultimate").getAsString().trim());
        } else if (json.has("ultimate_ability")) {
            style.ultimateId = ResourceLocation.tryParse(json.get("ultimate_ability").getAsString().trim());
        }
        style.parseEventsFromJson(json);
        return style;
    }

    /**
     * Converts this FightStyle into an equivalent CombatItem.
     *
     * @return Converted CombatItem instance.
     */
    public CombatItem toCombatItem() {
        CombatItem item = new CombatItem();
        item.setId(this.id);
        item.stances = this.stances;
        item.moveset = this.moveset;
        item.weaponCategory = this.weaponCategory != null ? this.weaponCategory : WeaponCategory.MELEE;
        item.weaponStyle = this.weaponStyle != null ? this.weaponStyle : "SWORD";
        item.handedness = this.handedness != null ? this.handedness : WeaponHandedness.ONE_HANDED;
        item.ultimateId = this.ultimateId;
        item.events.putAll(this.events);
        return item;
    }

    /**
     * Converts this FightStyle into an equivalent CombatItem.
     *
     * @return Converted CombatItem instance.
     */
    public CombatItem toCombatScript() {
        return toCombatItem();
    }

    /**
     * Alias method for backwards compatibility.
     *
     * @return Converted CombatItem instance.
     */
    public CombatItem toOverride() {
        return toCombatItem();
    }
}
