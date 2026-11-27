package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import org.jetbrains.annotations.Nullable;

/**
 * Component storing unified activation costs and resource policies for any {@link Ability}
 * (cooldown ticks, combat energy cost, Style Points requirement, style consumption, and energy decay freeze).
 * Supports both nested {@code cost { ... }} blocks and flat root-level keys.
 */
@HnsComponent(
        value = "cost",
        aliases = {"ability_activation"},
        targets = {Ability.class},
        rootLevel = true,
        scope = PropertyScope.SETUP_THEN_ROOT,
        presenceKeys = {
                "cooldown", "cooldownTicks", "cooldown_ticks",
                "requiredStylePoints", "required_style_points", "stylePoints", "style_points",
                "consumeAllStyle", "consume_all_style",
                "freezeEnergyDecay", "freeze_energy_decay",
                "energyCost", "energy_cost", "energy",
                "requireResource", "require_resource"
        }
)
public class AbilityActivationComponent implements ScriptComponent {

    private int cooldownTicks;
    private int requiredStylePoints;
    private boolean consumeAllStyle;
    private boolean freezeEnergyDecay;
    private double energyCost;
    private ResourceCostSpec costSpec;

    public AbilityActivationComponent() {
        this.costSpec = ResourceCostSpec.EMPTY;
    }

    public AbilityActivationComponent(
            int cooldownTicks,
            int requiredStylePoints,
            boolean consumeAllStyle,
            boolean freezeEnergyDecay,
            double energyCost
    ) {
        this(cooldownTicks, requiredStylePoints, consumeAllStyle, freezeEnergyDecay, energyCost, ResourceCostSpec.EMPTY);
    }

    public AbilityActivationComponent(
            int cooldownTicks,
            int requiredStylePoints,
            boolean consumeAllStyle,
            boolean freezeEnergyDecay,
            double energyCost,
            @Nullable ResourceCostSpec costSpec
    ) {
        this.cooldownTicks = Math.max(0, cooldownTicks);
        this.requiredStylePoints = Math.max(0, requiredStylePoints);
        this.consumeAllStyle = consumeAllStyle;
        this.freezeEnergyDecay = freezeEnergyDecay;
        this.energyCost = Math.max(0.0, energyCost);
        this.costSpec = costSpec != null ? costSpec : ResourceCostSpec.EMPTY;
    }

    @HnsPostLoad
    private void onLoad(@Nullable ScriptableObject owner, @Nullable JsonObject rootJson) {
        if (rootJson == null) {
            return;
        }
        JsonObject costObj = rootJson.has("cost") && rootJson.get("cost").isJsonObject()
                ? rootJson.getAsJsonObject("cost")
                : null;
        JsonObject setupObj = rootJson.has("setup") && rootJson.get("setup").isJsonObject()
                ? rootJson.getAsJsonObject("setup")
                : null;

        ResourceCostSpec parsedCostSpec = ResourceCostSpec.fromCostJson(costObj);

        int cooldown = readInt(0, costObj, setupObj, rootJson, "cooldown", "cooldownTicks", "cooldown_ticks");
        boolean isExplicitUltimate = (owner instanceof Ability ability && ability.isUltimate())
                || Ability.isUltimateDeclaredOrInferred(setupObj, rootJson);
        int defaultStyle = isExplicitUltimate ? 100 : 0;

        int parsedStyleFromCost = parsedCostSpec.extractStyleCost();
        int fallbackStyle = parsedStyleFromCost > 0 ? parsedStyleFromCost : defaultStyle;
        int resolvedStyle = readInt(fallbackStyle, costObj, setupObj, rootJson,
                "stylePoints", "style_points", "requiredStylePoints", "required_style_points");
        boolean resolvedConsumeAll = readBoolean(isExplicitUltimate, costObj, setupObj, rootJson,
                "consumeAllStyle", "consume_all_style");
        boolean resolvedFreezeDecay = readBoolean(isExplicitUltimate, costObj, setupObj, rootJson,
                "freezeEnergyDecay", "freeze_energy_decay");
        double parsedEnergyFromCost = parsedCostSpec.extractEnergyCost();
        double resolvedEnergy = readDouble(parsedEnergyFromCost, costObj, setupObj, rootJson,
                "energy", "energyCost", "energy_cost");

        this.cooldownTicks = Math.max(0, cooldown);
        this.requiredStylePoints = Math.max(0, resolvedStyle);
        this.consumeAllStyle = resolvedConsumeAll;
        this.freezeEnergyDecay = resolvedFreezeDecay;
        this.energyCost = Math.max(0.0, resolvedEnergy);
        this.costSpec = parsedCostSpec != null ? parsedCostSpec : ResourceCostSpec.EMPTY;
    }

    public ResourceCostSpec getCostSpec() {
        return ResourceCostSpec.combineWithLegacyEnergy(this.costSpec, this.energyCost);
    }

    @Override
    public String getComponentId() {
        return "ability_activation";
    }

    public int getCooldownTicks() {
        return this.cooldownTicks;
    }

    public int getRequiredStylePoints() {
        return this.requiredStylePoints;
    }

    public boolean isConsumeAllStyle() {
        return this.consumeAllStyle;
    }

    public boolean isFreezeEnergyDecay() {
        return this.freezeEnergyDecay;
    }

    public double getEnergyCost() {
        return this.energyCost;
    }

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof Ability ability) {
            if (this.cooldownTicks > 0) {
                ability.setCooldownTicks(this.cooldownTicks);
            }
            ability.setRequiredStylePoints(this.requiredStylePoints);
            ability.setConsumeAllStyle(this.consumeAllStyle);
            ability.setFreezeEnergyDecay(this.freezeEnergyDecay);
            ability.setEnergyCost(this.energyCost);
            ability.setCostSpec(getCostSpec());
        }
    }

    private static int readInt(int fallbackValue, @Nullable JsonObject first, @Nullable JsonObject second, JsonObject third, String... keys) {
        for (String key : keys) {
            JsonElement elem = findElement(first, second, third, key);
            if (elem != null && elem.isJsonPrimitive() && elem.getAsJsonPrimitive().isNumber()) {
                return elem.getAsInt();
            }
        }
        return fallbackValue;
    }

    private static double readDouble(double fallbackValue, @Nullable JsonObject first, @Nullable JsonObject second, JsonObject third, String... keys) {
        for (String key : keys) {
            JsonElement elem = findElement(first, second, third, key);
            if (elem != null && elem.isJsonPrimitive() && elem.getAsJsonPrimitive().isNumber()) {
                return elem.getAsDouble();
            }
        }
        return fallbackValue;
    }

    private static boolean readBoolean(boolean fallbackValue, @Nullable JsonObject first, @Nullable JsonObject second, JsonObject third, String... keys) {
        for (String key : keys) {
            JsonElement elem = findElement(first, second, third, key);
            if (elem != null && elem.isJsonPrimitive() && elem.getAsJsonPrimitive().isBoolean()) {
                return elem.getAsBoolean();
            }
        }
        return fallbackValue;
    }

    @Nullable
    private static JsonElement findElement(@Nullable JsonObject first, @Nullable JsonObject second, @Nullable JsonObject third, String key) {
        if (first != null && first.has(key) && !first.get(key).isJsonNull()) {
            return first.get(key);
        }
        if (second != null && second.has(key) && !second.get(key).isJsonNull()) {
            return second.get(key);
        }
        if (third != null && third.has(key) && !third.get(key).isJsonNull()) {
            return third.get(key);
        }
        return null;
    }
}

