package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.minecraft.resources.ResourceLocation;

/**
 * Specialized {@link Ability} representing an active basic combat ability (such as a skill or maneuver).
 * Supports an optional cooldown, optional icon for HUD rendering, and a nullable logical keybind slot.
 */
public class BasicAbility extends Ability {

    private int cooldownTicks = 0;

    public BasicAbility() {
        super();
    }

    public BasicAbility(ResourceLocation id) {
        super(id);
    }

    @Override
    public String getAbilityType() {
        return "basic_ability";
    }

    @Override
    public AbilityHudFrame getHudFrame() {
        return AbilityHudFrame.ABILITY;
    }

    @Override
    public boolean hasHudSlot() {
        return this.icon != null && !this.icon.isBlank();
    }

    @Override
    public boolean isActiveTriggerable() {
        return true;
    }

    /**
     * Gets the cooldown duration of this basic ability in game ticks.
     *
     * @return Cooldown duration in ticks.
     */
    public int getCooldownTicks() {
        return this.cooldownTicks;
    }

    /**
     * Sets the cooldown duration of this basic ability in game ticks.
     *
     * @param cooldownTicks Cooldown duration in ticks.
     */
    public void setCooldownTicks(int cooldownTicks) {
        this.cooldownTicks = Math.max(0, cooldownTicks);
    }

    /**
     * Record-style accessor for cooldown ticks.
     *
     * @return Cooldown duration in ticks.
     */
    public int cooldownTicks() {
        return this.cooldownTicks;
    }

    /**
     * Deserializes a {@link BasicAbility} from a root {@link JsonObject}.
     *
     * @param json The parsed JSON representation.
     * @return Populated {@link BasicAbility} instance.
     */
    public static BasicAbility fromJson(JsonObject json) {
        BasicAbility ability = new BasicAbility();
        populateAbilityFromJson(ability, json, false, false);
        JsonObject setup = json != null && json.has("setup") && json.get("setup").isJsonObject()
                ? json.getAsJsonObject("setup")
                : null;
        Integer cooldown = readOptionalInt(setup, json, "cooldown", "cooldownTicks", "cooldown_ticks");
        if (cooldown != null) {
            ability.setCooldownTicks(cooldown);
        }
        return ability;
    }

    /**
     * Builds and populates a {@link BasicAbility} from a compiled {@link ParsedHnsScript}.
     *
     * @param parsed The parsed script AST and metadata.
     * @return Populated {@link BasicAbility} instance, or null if {@code parsed} is null.
     */
    public static BasicAbility fromParsedScript(ParsedHnsScript parsed) {
        if (parsed == null) {
            return null;
        }
        BasicAbility ability = fromJson(parsed.rootObject());
        ability.populateFromParsedScript(parsed);
        return ability;
    }
}

