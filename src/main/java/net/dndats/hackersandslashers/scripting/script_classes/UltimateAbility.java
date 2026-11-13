package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.minecraft.resources.ResourceLocation;

/**
 * Specialized Ability representing a weapon or stance ultimate attack.
 * Requires combat Style Points, integrates with HUD meter states, and controls energy decay.
 */
public class UltimateAbility extends Ability {

    private int requiredStylePoints = 100;
    private boolean consumeAllStyle = true;
    private boolean freezeEnergyDecay = true;

    public UltimateAbility() {
        super();
        this.keybind = "ultimate";
    }

    public UltimateAbility(ResourceLocation id) {
        super(id);
        this.keybind = "ultimate";
    }

    @Override
    public String getAbilityType() {
        return "ultimate";
    }

    @Override
    public AbilityHudFrame getHudFrame() {
        return AbilityHudFrame.ULTIMATE;
    }

    @Override
    public boolean hasHudSlot() {
        return true;
    }

    @Override
    public boolean isActiveTriggerable() {
        return true;
    }

    public int getRequiredStylePoints() {
        return this.requiredStylePoints;
    }

    public void setRequiredStylePoints(int requiredStylePoints) {
        this.requiredStylePoints = requiredStylePoints;
    }

    public int requiredStylePoints() {
        return this.requiredStylePoints;
    }

    public boolean isConsumeAllStyle() {
        return this.consumeAllStyle;
    }

    public void setConsumeAllStyle(boolean consumeAllStyle) {
        this.consumeAllStyle = consumeAllStyle;
    }

    public boolean isFreezeEnergyDecay() {
        return this.freezeEnergyDecay;
    }

    public void setFreezeEnergyDecay(boolean freezeEnergyDecay) {
        this.freezeEnergyDecay = freezeEnergyDecay;
    }

    public static UltimateAbility fromJson(JsonObject json) {
        UltimateAbility ultimate = new UltimateAbility();
        populateAbilityFromJson(ultimate, json, true, true);
        return ultimate;
    }

    public static UltimateAbility fromParsedScript(ParsedHnsScript parsed) {
        if (parsed == null) return null;
        UltimateAbility ultimate = fromJson(parsed.rootObject());
        ultimate.populateFromParsedScript(parsed);
        return ultimate;
    }
}
