package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.components.AbilityActivationComponent;
import net.dndats.hackersandslashers.scripting.components.ResourceCostSpec;
import net.dndats.hackersandslashers.scripting.components.SetupValidator;
import net.dndats.hackersandslashers.scripting.enums.AbilityType;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Unified {@link ScriptableObject} representing all player combat abilities ({@code PASSIVE}, {@code ACTIVE},
 * and {@code ULTIMATE}). Behavioral differences are driven polymorphically by {@link AbilityType} and
 * {@link AbilityActivationComponent}.
 */
public class Ability extends ScriptableObject {

    /**
     * Defines the HUD slot frame style associated with an ability type.
     */
    public enum AbilityHudFrame {
        NONE,
        ABILITY,
        ULTIMATE
    }

    protected AbilityType abilityType = AbilityType.PASSIVE;
    protected String icon = null;
    protected int durationTicks = 0;
    @Nullable
    protected String keybind = null;
    protected int cooldownTicks = 0;
    protected int requiredStylePoints = 0;
    protected boolean consumeAllStyle = false;
    protected boolean freezeEnergyDecay = false;
    protected double energyCost = 0.0;
    protected ResourceCostSpec costSpec = ResourceCostSpec.EMPTY;
    protected final Map<String, Object> properties = new HashMap<>();
    protected final Map<String, Object> declaredParameters = new LinkedHashMap<>();

    public Ability() {
        super();
    }

    public Ability(ResourceLocation id) {
        super(id);
    }

    /**
     * Constructs an ability configured with an explicit {@link AbilityType}.
     * Ultimates default to keybind {@code "ultimate"}, 100 required Style Points,
     * consuming all style, and freezing energy decay during execution.
     *
     * @param id          Ability registry ID.
     * @param abilityType Activation classification.
     */
    public Ability(ResourceLocation id, AbilityType abilityType) {
        super(id);
        setAbilityType(abilityType);
    }

    /**
     * Returns the {@link AbilityType} classification of this ability.
     *
     * @return Active {@link AbilityType}.
     */
    public AbilityType getType() {
        return this.abilityType;
    }

    /**
     * Configures the {@link AbilityType} classification and seeds sensible defaults when switching to {@code ULTIMATE}.
     *
     * @param abilityType Target type (null defaults to {@link AbilityType#PASSIVE}).
     */
    public void setAbilityType(@Nullable AbilityType abilityType) {
        this.abilityType = abilityType != null ? abilityType : AbilityType.PASSIVE;
        if (this.abilityType == AbilityType.PASSIVE) {
            this.keybind = null;
        } else if (this.abilityType == AbilityType.ULTIMATE) {
            if (this.keybind == null) {
                this.keybind = "ultimate";
            }
            if (this.requiredStylePoints == 0) {
                this.requiredStylePoints = 100;
            }
            this.consumeAllStyle = true;
            this.freezeEnergyDecay = true;
        }
    }

    /**
     * Returns the canonical ability type string ({@code "passive"}, {@code "active"}, or {@code "ultimate"}).
     *
     * @return Canonical ability type name.
     */
    public String getAbilityType() {
        return this.abilityType.canonicalName();
    }

    /**
     * Returns the HUD frame style used when rendering this ability.
     *
     * @return The target {@link AbilityHudFrame}.
     */
    public AbilityHudFrame getHudFrame() {
        return this.abilityType.defaultHudFrame();
    }

    /**
     * Indicates whether this ability occupies a visible slot on the Combat HUD.
     *
     * @return {@code true} if the ability renders in the HUD.
     */
    public boolean hasHudSlot() {
        return this.abilityType.hasHudSlot(this.icon);
    }

    /**
     * Indicates whether this ability can be actively triggered via player input.
     *
     * @return {@code true} for active/ultimate abilities, {@code false} for passives.
     */
    public boolean isActiveTriggerable() {
        return this.abilityType.isActiveTriggerable();
    }

    public boolean isPassive() {
        return this.abilityType == AbilityType.PASSIVE;
    }

    public boolean isActive() {
        return this.abilityType == AbilityType.ACTIVE;
    }

    public boolean isUltimate() {
        return this.abilityType == AbilityType.ULTIMATE;
    }

    @Nullable
    public String getKeybind() {
        return this.keybind;
    }

    /**
     * Sets the logical keybind identifier for activating this ability (ignored for {@link AbilityType#PASSIVE}).
     *
     * @param keybind Keybind identifier, or null if not actively bound.
     */
    public void setKeybind(@Nullable String keybind) {
        if (this.abilityType == AbilityType.PASSIVE) {
            this.keybind = null;
            return;
        }
        this.keybind = (keybind != null && !keybind.isBlank()) ? keybind.trim() : null;
    }

    @Nullable
    public String keybind() {
        return this.keybind;
    }

    public String getIcon() {
        return this.icon;
    }

    public void setIcon(String icon) {
        this.icon = icon;
    }

    public String icon() {
        return this.icon;
    }

    public int getDurationTicks() {
        return this.durationTicks;
    }

    public void setDurationTicks(int durationTicks) {
        this.durationTicks = durationTicks;
    }

    public int durationTicks() {
        return this.durationTicks;
    }

    public int getCooldownTicks() {
        return this.cooldownTicks;
    }

    public void setCooldownTicks(int cooldownTicks) {
        this.cooldownTicks = Math.max(0, cooldownTicks);
    }

    public int cooldownTicks() {
        return this.cooldownTicks;
    }

    public int getRequiredStylePoints() {
        return this.requiredStylePoints;
    }

    public void setRequiredStylePoints(int requiredStylePoints) {
        this.requiredStylePoints = Math.max(0, requiredStylePoints);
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

    public double getEnergyCost() {
        return this.energyCost;
    }

    public void setEnergyCost(double energyCost) {
        this.energyCost = Math.max(0.0, energyCost);
    }

    public ResourceCostSpec getCostSpec() {
        return ResourceCostSpec.combineWithLegacyEnergy(this.costSpec, this.energyCost);
    }

    public void setCostSpec(@Nullable ResourceCostSpec costSpec) {
        this.costSpec = costSpec != null ? costSpec : ResourceCostSpec.EMPTY;
    }

    public Map<String, Object> getProperties() {
        return this.properties;
    }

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
     * Deserializes a unified {@link Ability} from a root {@link JsonObject}.
     * Requires a {@code setup} block with a non-blank {@code id}, resolves or infers {@link AbilityType},
     * and extracts activation cost/cooldown components and combat events.
     *
     * @param json Root JSON representation.
     * @return Populated {@link Ability} instance.
     */
    public static Ability fromJson(JsonObject json) {
        JsonObject setup = SetupValidator.requireSetupBlock(json, "ability");
        String rawId = SetupValidator.requireNonBlankString(setup, "id", "ability");

        AbilityType resolvedType = resolveAbilityType(setup, json);
        Ability ability = new Ability(ResourceLocation.parse(rawId), resolvedType);

        String icon = readOptionalString(setup, json, "icon", "abilityIcon");
        if (icon != null) {
            ability.setIcon(icon);
        }

        Integer duration = readOptionalInt(setup, json, "duration", "durationTicks");
        if (duration != null) {
            ability.setDurationTicks(duration);
        }

        String configuredKeybind = readOptionalString(setup, json, "keybind", "defaultKeybind");
        if (configuredKeybind != null) {
            ability.setKeybind(configuredKeybind);
        }

        Integer cooldown = readOptionalInt(setup, json, "cooldown", "cooldownTicks", "cooldown_ticks");
        if (cooldown != null) {
            ability.setCooldownTicks(cooldown);
        }

        ability.populateLooseComponents(json);
        ability.parseEventsFromJson(json);
        return ability;
    }

    /**
     * Builds and populates a unified {@link Ability} from a compiled {@link ParsedHnsScript}.
     *
     * @param parsed Parsed HnScript AST container.
     * @return Populated {@link Ability}, or {@code null} if {@code parsed} is null.
     */
    @Nullable
    public static Ability fromParsedScript(@Nullable ParsedHnsScript parsed) {
        if (parsed == null) {
            return null;
        }
        Ability ability = fromJson(parsed.rootObject());
        ability.populateFromParsedScript(parsed);
        return ability;
    }

    private static AbilityType resolveAbilityType(JsonObject setup, JsonObject root) {
        String declared = readOptionalString(setup, root, "type", "activation", "abilityType");
        AbilityType explicit = AbilityType.fromString(declared);
        if (explicit != null) {
            return explicit;
        }

        boolean hasCostOrStyle = (root != null && root.has("cost") && root.get("cost").isJsonObject())
                || getPresentElement(setup, root, "requiredStylePoints") != null
                || getPresentElement(setup, root, "required_style_points") != null
                || getPresentElement(setup, root, "stylePoints") != null
                || getPresentElement(setup, root, "consumeAllStyle") != null
                || getPresentElement(setup, root, "freezeEnergyDecay") != null;
        if (hasCostOrStyle) {
            return AbilityType.ULTIMATE;
        }

        boolean hasActiveTriggers = getPresentElement(setup, root, "keybind") != null
                || getPresentElement(setup, root, "defaultKeybind") != null
                || getPresentElement(setup, root, "cooldown") != null
                || getPresentElement(setup, root, "cooldownTicks") != null
                || getPresentElement(setup, root, "cooldown_ticks") != null
                || getPresentElement(setup, root, "energyCost") != null;
        return hasActiveTriggers ? AbilityType.ACTIVE : AbilityType.PASSIVE;
    }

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
