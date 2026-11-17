package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.components.SetupValidator;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Abstract base ScriptableObject representing an activatable, passive, or ultimate combat ability.
 * Defines the polymorphic HUD/activation contract, optional keybind identifier, duration ticks, and custom properties.
 */
public abstract class Ability extends ScriptableObject {

    /**
     * Defines the HUD slot frame style associated with an ability subtype.
     */
    public enum AbilityHudFrame {
        NONE,
        ABILITY,
        ULTIMATE
    }

    protected String icon = null;
    protected int durationTicks = 0;
    @Nullable
    protected String keybind = null;
    protected final Map<String, Object> properties = new HashMap<>();
    protected final Map<String, Object> declaredParameters = new LinkedHashMap<>();

    public Ability() {
        super();
    }

    public Ability(ResourceLocation id) {
        super(id);
    }

    /**
     * Returns the canonical script type identifier for this ability subtype.
     *
     * @return Canonical ability type name (e.g., "ultimate", "basic_ability", "passive_ability").
     */
    public abstract String getAbilityType();

    /**
     * Returns the HUD frame style used when rendering this ability.
     *
     * @return The target {@link AbilityHudFrame}.
     */
    public abstract AbilityHudFrame getHudFrame();

    /**
     * Indicates whether this ability occupies a visible slot on the Combat HUD.
     *
     * @return {@code true} if the ability renders in the HUD.
     */
    public abstract boolean hasHudSlot();

    /**
     * Indicates whether this ability can be actively triggered via player input.
     *
     * @return {@code true} for active/ultimate abilities, {@code false} for passives.
     */
    public abstract boolean isActiveTriggerable();

    /**
     * Gets the optional logical keybind identifier for activating this ability (null for passives).
     *
     * @return The keybind identifier, or null if not bound.
     */
    @Nullable
    public String getKeybind() {
        return this.keybind;
    }

    /**
     * Sets the logical keybind identifier for activating this ability.
     *
     * @param keybind Keybind identifier, or null if not actively bound.
     */
    public void setKeybind(@Nullable String keybind) {
        this.keybind = (keybind != null && !keybind.isBlank()) ? keybind.trim() : null;
    }

    /**
     * Record-style accessor for the keybind identifier.
     *
     * @return The keybind identifier, or null if not bound.
     */
    @Nullable
    public String keybind() {
        return this.keybind;
    }

    /**
     * Gets the icon texture path or Base64 payload for this ability.
     *
     * @return The raw icon string or null if not defined.
     */
    public String getIcon() {
        return this.icon;
    }

    /**
     * Sets the icon texture path or Base64 payload for this ability.
     *
     * @param icon The raw icon string or Base64 payload.
     */
    public void setIcon(String icon) {
        this.icon = icon;
    }

    /**
     * Record-style accessor for the icon string.
     *
     * @return The raw icon string or null if not defined.
     */
    public String icon() {
        return this.icon;
    }

    /**
     * Gets the active duration of the ability in game ticks.
     *
     * @return Duration in ticks.
     */
    public int getDurationTicks() {
        return this.durationTicks;
    }

    /**
     * Sets the active duration of the ability in game ticks.
     *
     * @param durationTicks Duration in ticks.
     */
    public void setDurationTicks(int durationTicks) {
        this.durationTicks = durationTicks;
    }

    /**
     * Record-style accessor for duration ticks.
     *
     * @return Duration in ticks.
     */
    public int durationTicks() {
        return this.durationTicks;
    }

    /**
     * Gets the procedural property map of the ability.
     *
     * @return Property map.
     */
    public Map<String, Object> getProperties() {
        return this.properties;
    }

    /**
     * Record-style accessor for procedural properties.
     *
     * @return Property map.
     */
    public Map<String, Object> properties() {
        return this.properties;
    }

    /**
     * Returns declared {@code param var} parameter defaults configured in this ability's {@code setup} block.
     *
     * @return Unmodifiable map of parameter names to default values.
     */
    public Map<String, Object> getDeclaredParameters() {
        return Collections.unmodifiableMap(this.declaredParameters);
    }

    @Override
    public void populateFromParsedScript(ParsedHnsScript script) {
        super.populateFromParsedScript(script);
        if (script != null && script.abilityParameters() != null) {
            this.declaredParameters.putAll(script.abilityParameters());
        }
    }

    /**
     * Populates common Ability fields from a JSON representation with configurable field requirements.
     *
     * @param ability         Target ability instance.
     * @param json            JsonObject containing serialized fields.
     * @param requireIcon     Whether the {@code icon} field is mandatory in {@code setup}.
     * @param requireDuration Whether the {@code duration} field is mandatory in {@code setup}.
     */
    protected static void populateAbilityFromJson(
            Ability ability,
            JsonObject json,
            boolean requireIcon,
            boolean requireDuration
    ) {
        String typeLabel = ability.getAbilityType();
        JsonObject setup = SetupValidator.requireSetupBlock(json, typeLabel);

        String rawId = SetupValidator.requireNonBlankString(setup, "id", typeLabel);
        ability.setId(ResourceLocation.parse(rawId));

        if (requireIcon) {
            String rawIcon = SetupValidator.requireAnyNonBlankString(setup, typeLabel, "icon", "abilityIcon");
            ability.setIcon(rawIcon);
        } else {
            String optionalIcon = readOptionalString(setup, json, "icon", "abilityIcon");
            ability.setIcon(optionalIcon);
        }

        if (requireDuration) {
            String durationKey = setup.has("duration") ? "duration" : "durationTicks";
            ability.setDurationTicks(SetupValidator.requireInt(setup, durationKey, typeLabel));
        } else {
            Integer optionalDuration = readOptionalInt(setup, json, "duration", "durationTicks");
            if (optionalDuration != null) {
                ability.setDurationTicks(optionalDuration);
            }
        }

        String configuredKeybind = readOptionalString(setup, json, "keybind", "defaultKeybind");
        if (configuredKeybind != null) {
            ability.setKeybind(configuredKeybind);
        }

        ability.populateLooseComponents(json);
        ability.parseEventsFromJson(json);
    }

    /**
     * Populates common Ability fields requiring icon and duration (legacy default behavior).
     *
     * @param ability Target ability instance.
     * @param json    JsonObject containing serialized fields.
     */
    protected static void populateAbilityFromJson(Ability ability, JsonObject json) {
        populateAbilityFromJson(ability, json, true, true);
    }

    /**
     * Reads an optional non-blank string field from {@code setup} first, then falls back to {@code root}.
     *
     * @param setup The setup JSON object.
     * @param root  The root JSON object.
     * @param keys  Candidate key names.
     * @return The trimmed string value, or {@code null} if not declared or null.
     */
    @Nullable
    protected static String readOptionalString(JsonObject setup, JsonObject root, String... keys) {
        for (String key : keys) {
            JsonElement elem = getPresentElement(setup, root, key);
            if (elem != null && elem.isJsonPrimitive()) {
                String value = elem.getAsString();
                if (value != null && !value.isBlank()) {
                    return value.trim();
                }
            }
        }
        return null;
    }

    /**
     * Reads an optional integer field from {@code setup} first, then falls back to {@code root}.
     *
     * @param setup The setup JSON object.
     * @param root  The root JSON object.
     * @param keys  Candidate key names.
     * @return The integer value, or {@code null} if absent or non-numeric.
     */
    @Nullable
    protected static Integer readOptionalInt(JsonObject setup, JsonObject root, String... keys) {
        for (String key : keys) {
            JsonElement elem = getPresentElement(setup, root, key);
            if (elem != null && elem.isJsonPrimitive() && elem.getAsJsonPrimitive().isNumber()) {
                return elem.getAsInt();
            }
        }
        return null;
    }

    @Nullable
    private static JsonElement getPresentElement(JsonObject setup, JsonObject root, String key) {
        if (setup != null && setup.has(key) && !setup.get(key).isJsonNull()) {
            return setup.get(key);
        }
        if (root != null && root.has(key) && !root.get(key).isJsonNull()) {
            return root.get(key);
        }
        return null;
    }
}

