package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Specialized {@link Ability} representing a background passive effect attached to runes or equipment.
 * Passive abilities execute reactively via scripted combat events and do not bind activation keys or HUD slots.
 */
public class PassiveAbility extends Ability {

    public PassiveAbility() {
        super();
    }

    public PassiveAbility(ResourceLocation id) {
        super(id);
    }

    @Override
    public String getAbilityType() {
        return "passive_ability";
    }

    @Override
    public AbilityHudFrame getHudFrame() {
        return AbilityHudFrame.NONE;
    }

    @Override
    public boolean hasHudSlot() {
        return false;
    }

    @Override
    public boolean isActiveTriggerable() {
        return false;
    }

    @Override
    public void setKeybind(@Nullable String keybind) {
        this.keybind = null;
    }

    /**
     * Deserializes a {@link PassiveAbility} from a root {@link JsonObject}.
     *
     * @param json The parsed JSON representation.
     * @return Populated {@link PassiveAbility} instance.
     */
    public static PassiveAbility fromJson(JsonObject json) {
        PassiveAbility ability = new PassiveAbility();
        populateAbilityFromJson(ability, json, false, false);
        return ability;
    }

    /**
     * Builds and populates a {@link PassiveAbility} from a compiled {@link ParsedHnsScript}.
     *
     * @param parsed The parsed script AST and metadata.
     * @return Populated {@link PassiveAbility} instance, or null if {@code parsed} is null.
     */
    public static PassiveAbility fromParsedScript(ParsedHnsScript parsed) {
        if (parsed == null) {
            return null;
        }
        PassiveAbility ability = fromJson(parsed.rootObject());
        ability.populateFromParsedScript(parsed);
        return ability;
    }
}

