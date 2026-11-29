package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.components.AbilityActivationComponent;
import net.dndats.hackersandslashers.scripting.components.ResourceCostSpec;
import net.dndats.hackersandslashers.scripting.enums.AbilityType;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.utils.helper.HnsSoundHelper;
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
@HnsObject(
        value = "ability",
        aliases = {"abilities"},
        directory = "scripts/abilities",
        capability = ScriptEventCapability.COMBAT_AND_VISUAL,
        syncOrder = 110,
        requireSetupBlock = true,
        requireSetupId = true
)
public class Ability extends CombatScriptableObject {

    /**
     * Defines the HUD slot frame style associated with an ability type.
     */
    public enum AbilityHudFrame {
        NONE,
        ABILITY,
        ULTIMATE
    }

    protected AbilityType abilityType = AbilityType.PASSIVE;
    @Nullable
    protected TooltipEntry tooltipEntry = null;
    @HnsProperty(value = "showInTooltip", aliases = {"tooltipVisible", "show_in_tooltip"})
    protected boolean showInTooltip = true;
    @HnsProperty(value = "durationTicks", aliases = {"duration"})
    protected int durationTicks = 0;
    @Nullable
    @HnsProperty(value = "keybind", aliases = {"defaultKeybind"})
    protected String keybind = null;
    @HnsProperty(value = "cooldownTicks", aliases = {"cooldown", "cooldown_ticks"})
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
        return this.abilityType.hasHudSlot(getIcon());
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

    private TooltipEntry ensureTooltipEntry() {
        if (this.tooltipEntry == null) {
            this.tooltipEntry = new TooltipEntry();
        }
        return this.tooltipEntry;
    }

    @Nullable
    public TooltipEntry getTooltipEntry() {
        return this.tooltipEntry;
    }

    public String getIcon() {
        return this.tooltipEntry != null ? this.tooltipEntry.icon : null;
    }

    public void setIcon(@Nullable String icon) {
        String normalized = (icon != null && !icon.isBlank()) ? icon : null;
        if (normalized == null && this.tooltipEntry == null) {
            return;
        }
        ensureTooltipEntry().icon = normalized;
    }

    public String icon() {
        return getIcon();
    }

    @Nullable
    public String getTitle() {
        return this.tooltipEntry != null ? this.tooltipEntry.title : null;
    }

    public void setTitle(@Nullable String title) {
        String normalized = (title != null && !title.isBlank()) ? title : null;
        if (normalized == null && this.tooltipEntry == null) {
            return;
        }
        ensureTooltipEntry().title = normalized;
    }

    @Nullable
    public String getDescription() {
        return this.tooltipEntry != null ? this.tooltipEntry.description : null;
    }

    public void setDescription(@Nullable String description) {
        String normalized = (description != null && !description.isBlank()) ? description : null;
        if (normalized == null && this.tooltipEntry == null) {
            return;
        }
        ensureTooltipEntry().description = normalized;
    }

    public boolean isShowInTooltip() {
        return this.showInTooltip;
    }

    public void setShowInTooltip(boolean showInTooltip) {
        this.showInTooltip = showInTooltip;
    }

    /**
     * Returns whether this ability should be rendered inside an item's tooltip description.
     * Abilities without title/description (such as {@code parry} or {@code jump_attack}) stay hidden by default.
     */
    public boolean shouldDisplayInTooltip() {
        if (!this.showInTooltip || this.tooltipEntry == null) {
            return false;
        }
        return (this.tooltipEntry.title != null && !this.tooltipEntry.title.isBlank())
                || (this.tooltipEntry.description != null && !this.tooltipEntry.description.isBlank());
    }

    /**
     * Converts this ability into a {@link TooltipEntry}, substituting any {@code {param}} placeholders
     * using {@code parameterValues}.
     */
    @Nullable
    public TooltipEntry toTooltipEntry(@Nullable Map<String, Object> parameterValues) {
        if (!shouldDisplayInTooltip()) {
            return null;
        }
        String resolvedTitle = interpolateTooltipPlaceholders(this.tooltipEntry.title, parameterValues);
        String resolvedDescription = interpolateTooltipPlaceholders(this.tooltipEntry.description, parameterValues);
        return new TooltipEntry(this.tooltipEntry.icon, resolvedTitle, resolvedDescription);
    }

    @Nullable
    private static String interpolateTooltipPlaceholders(@Nullable String text, @Nullable Map<String, Object> params) {
        if (text == null || params == null || params.isEmpty() || !text.contains("{")) {
            return text;
        }
        String result = text;
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                continue;
            }
            String token = "{" + entry.getKey() + "}";
            if (result.contains(token)) {
                result = result.replace(token, formatTooltipParamValue(entry.getValue()));
            }
        }
        return result;
    }

    private static String formatTooltipParamValue(Object value) {
        if (value instanceof Number num) {
            double d = num.doubleValue();
            if (Double.isFinite(d) && d == Math.rint(d)) {
                return Long.toString((long) d);
            }
            return Double.toString(d);
        }
        return String.valueOf(value);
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
            for (Map.Entry<String, Object> entry : script.abilityParameters().entrySet()) {
                Object val = entry.getValue();
                if (val instanceof String str && HnsSoundHelper.isSoundParameterKey(entry.getKey())) {
                    val = HnsSoundHelper.resolveSoundString(str);
                }
                this.declaredParameters.put(entry.getKey(), val);
            }
        }
    }

    @HnsPostLoad
    private void finalizeAbility(JsonObject json) {
        if (json == null) {
            return;
        }
        JsonObject setup = json.has("setup") && json.get("setup").isJsonObject()
                ? json.getAsJsonObject("setup")
                : null;

        AbilityType resolvedType = resolveAbilityType(setup, json);
        AbilityActivationComponent activation = getComponent(AbilityActivationComponent.class);
        if (activation == null) {
            setAbilityType(resolvedType);
        } else {
            this.abilityType = resolvedType;
            if (this.abilityType == AbilityType.PASSIVE) {
                this.keybind = null;
            } else if (this.abilityType == AbilityType.ULTIMATE && (this.keybind == null || this.keybind.isBlank())) {
                this.keybind = "ultimate";
            }
        }
        setKeybind(this.keybind);

        JsonObject descriptionBlock = getOptionalObject(setup, json, "description");
        if (descriptionBlock == null) {
            descriptionBlock = getOptionalObject(setup, json, "tooltip");
        }
        if (descriptionBlock != null) {
            TooltipEntry parsedBlock = HnsComponentSchema.of(TooltipEntry.class)
                    .instantiateAndPopulate(descriptionBlock, null);
            if (parsedBlock.icon != null && !parsedBlock.icon.isBlank()) {
                setIcon(parsedBlock.icon);
            }
            if (parsedBlock.title != null && !parsedBlock.title.isBlank()) {
                setTitle(parsedBlock.title);
            }
            if (parsedBlock.description != null && !parsedBlock.description.isBlank()) {
                setDescription(parsedBlock.description);
            }
        }

        String icon = readOptionalString(setup, json, "icon", "abilityIcon");
        if (icon != null && getIcon() == null) {
            setIcon(icon);
        }

        String title = readOptionalString(setup, json, "title", "abilityTitle", "tooltipTitle");
        if (title != null && getTitle() == null) {
            setTitle(title);
        }

        String description = readOptionalString(setup, json, "description", "abilityDescription", "tooltipDescription");
        if (description != null && getDescription() == null) {
            setDescription(description);
        }

        Boolean explicitTooltipToggle = readOptionalBoolean(setup, json, "showInTooltip", "tooltipVisible", "show_in_tooltip");
        if (explicitTooltipToggle == null && descriptionBlock != null) {
            Boolean nestedToggle = readOptionalBoolean(descriptionBlock, null, "showInTooltip", "visible", "enabled");
            if (nestedToggle != null) {
                setShowInTooltip(nestedToggle);
            }
        }
    }

    /**
     * Checks whether the given setup/root JSON declares or implies an {@link AbilityType#ULTIMATE}.
     */
    public static boolean isUltimateDeclaredOrInferred(@Nullable JsonObject setup, @Nullable JsonObject root) {
        return resolveAbilityType(setup, root) == AbilityType.ULTIMATE;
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
    protected static Boolean readOptionalBoolean(JsonObject setup, JsonObject root, String... keys) {
        for (String key : keys) {
            JsonElement elem = getPresentElement(setup, root, key);
            if (elem != null && elem.isJsonPrimitive() && elem.getAsJsonPrimitive().isBoolean()) {
                return elem.getAsBoolean();
            }
        }
        return null;
    }

    @Nullable
    protected static JsonObject getOptionalObject(JsonObject setup, JsonObject root, String key) {
        JsonElement elem = getPresentElement(setup, root, key);
        return elem != null && elem.isJsonObject() ? elem.getAsJsonObject() : null;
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
