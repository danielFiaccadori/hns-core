package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.enums.WeaponCategory;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.scripting.enums.WeaponStyle;
import java.util.ArrayList;
import java.util.List;

public class FightStyle {
    public List<String> triggerItems = new ArrayList<>();
    public int priority = 0;
    public StancesData stances;
    public MovesetData moveset;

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
        return style;
    }

    public CombatScript toCombatScript() {
        CombatScript script = new CombatScript();
        script.stances = this.stances;
        script.moveset = this.moveset;
        script.weaponCategory = WeaponCategory.MELEE;
        script.weaponStyle = WeaponStyle.UNKNOWN;
        script.handedness = WeaponHandedness.ONE_HANDED;
        return script;
    }

    public CombatScript toOverride() {
        return toCombatScript();
    }
}
