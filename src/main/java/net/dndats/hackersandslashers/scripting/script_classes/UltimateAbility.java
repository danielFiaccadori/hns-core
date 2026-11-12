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
    }

    public UltimateAbility(ResourceLocation id) {
        super(id);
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
        populateAbilityFromJson(ultimate, json);

        if (json.has("requiredStylePoints")) {
            ultimate.setRequiredStylePoints(json.get("requiredStylePoints").getAsInt());
        } else if (json.has("styleCost")) {
            ultimate.setRequiredStylePoints(json.get("styleCost").getAsInt());
        }

        if (json.has("consumeAllStyle")) {
            ultimate.setConsumeAllStyle(json.get("consumeAllStyle").getAsBoolean());
        }

        if (json.has("freezeEnergyDecay")) {
            ultimate.setFreezeEnergyDecay(json.get("freezeEnergyDecay").getAsBoolean());
        }

        return ultimate;
    }

    public static UltimateAbility fromParsedScript(ParsedHnsScript parsed) {
        if (parsed == null) return null;
        UltimateAbility ultimate = fromJson(parsed.rootObject());
        ultimate.populateFromParsedScript(parsed);
        return ultimate;
    }
}
