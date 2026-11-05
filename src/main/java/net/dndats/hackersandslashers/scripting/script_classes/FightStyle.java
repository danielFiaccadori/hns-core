package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.enums.WeaponCategory;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.scripting.enums.WeaponStyle;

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
        style.parseEventsFromJson(json);
        return style;
    }

    /**
     * Converts this FightStyle into an equivalent CombatScript.
     *
     * @return Converted CombatScript instance.
     */
    public CombatScript toCombatScript() {
        CombatScript script = new CombatScript();
        script.setId(this.id);
        script.stances = this.stances;
        script.moveset = this.moveset;
        script.weaponCategory = WeaponCategory.MELEE;
        script.weaponStyle = WeaponStyle.UNKNOWN;
        script.handedness = WeaponHandedness.ONE_HANDED;
        script.events.putAll(this.events);
        return script;
    }

    /**
     * Alias method for backwards compatibility.
     *
     * @return Converted CombatScript instance.
     */
    public CombatScript toOverride() {
        return toCombatScript();
    }
}
