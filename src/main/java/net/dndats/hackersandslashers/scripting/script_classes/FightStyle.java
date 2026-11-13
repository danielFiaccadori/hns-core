package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.components.SetupValidator;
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
        JsonObject setup = SetupValidator.requireSetupBlock(json, "fightstyle");

        FightStyle style = new FightStyle();
        if (json.has("trigger_items")) {
            json.getAsJsonArray("trigger_items").forEach(e -> style.triggerItems.add(e.getAsString()));
        } else if (setup.has("trigger_items")) {
            setup.getAsJsonArray("trigger_items").forEach(e -> style.triggerItems.add(e.getAsString()));
        }
        if (json.has("priority") && !json.get("priority").isJsonNull()) {
            style.priority = json.get("priority").getAsInt();
        } else if (setup.has("priority") && !setup.get("priority").isJsonNull()) {
            style.priority = setup.get("priority").getAsInt();
        }

        style.weaponCategory = WeaponCategory.valueOf(
                SetupValidator.requireNonBlankString(setup, "weaponCategory", "fightstyle").toUpperCase()
        );
        style.weaponStyle = SetupValidator.requireNonBlankString(setup, "weaponStyle", "fightstyle");
        style.handedness = WeaponHandedness.valueOf(
                SetupValidator.requireNonBlankString(setup, "handedness", "fightstyle").toUpperCase()
        );

        SetupValidator.requireKeyPresent(setup, "fightstyle", "ultimate", "ultimate_ability");
        String ultimateKey = setup.has("ultimate") ? "ultimate" : "ultimate_ability";
        JsonElement ultimateElem = setup.get(ultimateKey);
        if (ultimateElem != null && !ultimateElem.isJsonNull()) {
            String rawUltimate = ultimateElem.getAsString().trim();
            if (!rawUltimate.isEmpty()) {
                style.ultimateId = ResourceLocation.tryParse(rawUltimate);
            }
        }

        style.stances = StancesData.fromJson(SetupValidator.requireObject(setup, "stances", "fightstyle"));
        style.moveset = MovesetData.fromJson(SetupValidator.requireObject(setup, "moveset", "fightstyle"));

        style.populateLooseComponents(json);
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
        item.copyComponentsFrom(this);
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
