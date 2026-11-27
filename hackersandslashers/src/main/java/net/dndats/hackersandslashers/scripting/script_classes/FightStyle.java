package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.enums.WeaponCategory;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.SetupValidator;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * Data model representing a combat fight style loaded from datapacks.
 * Overrides player stances and combo movesets when specific trigger items or tags are wielded.
 */
@HnsObject(
        value = "fightstyle",
        aliases = {"fight_style", "fightstyles"},
        directory = "scripts/fightstyles",
        capability = ScriptEventCapability.COMBAT_AND_VISUAL,
        syncOrder = 60,
        requireSetupBlock = true,
        requireSetupId = false
)
public class FightStyle extends CombatScriptableObject {

    @HnsProperty("trigger_items")
    public List<String> triggerItems = new ArrayList<>();

    @HnsProperty("priority")
    public int priority = 0;

    @HnsProperty(value = "stances", scope = PropertyScope.SETUP_ONLY, required = true)
    public StancesData stances;

    @HnsProperty(value = "moveset", scope = PropertyScope.SETUP_ONLY, required = true)
    public MovesetData moveset;

    @HnsProperty(value = "weaponCategory", scope = PropertyScope.SETUP_ONLY, required = true)
    public WeaponCategory weaponCategory = null;

    @HnsProperty(value = "handedness", scope = PropertyScope.SETUP_ONLY, required = true)
    public WeaponHandedness handedness = null;

    @HnsProperty(value = "weaponStyle", scope = PropertyScope.SETUP_ONLY, required = true)
    public String weaponStyle = null;

    @HnsProperty(value = "ultimate", aliases = {"ultimate_ability"}, scope = PropertyScope.SETUP_ONLY, scriptRef = true)
    public ResourceLocation ultimateId = null;

    public FightStyle() {
        super();
    }

    @HnsPostLoad
    private void validateSetup(JsonObject rootJson) {
        if (this.weaponStyle == null || this.weaponStyle.isBlank()) {
            throw new IllegalArgumentException("Missing required non-blank property 'weaponStyle' in fightstyle.");
        }
        JsonObject setup = (rootJson != null && rootJson.has("setup") && rootJson.get("setup").isJsonObject())
                ? rootJson.getAsJsonObject("setup")
                : new JsonObject();
        SetupValidator.requireKeyPresent(setup, "fightstyle", "ultimate", "ultimate_ability");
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
        item.getEvents().putAll(this.events);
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
