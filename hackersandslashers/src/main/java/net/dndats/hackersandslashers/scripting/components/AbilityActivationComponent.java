package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.enums.AbilityType;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import org.jetbrains.annotations.Nullable;

/**
 * Component storing unified activation costs and resource policies for any {@link Ability}
 * (cooldownTicks, energy/resource cost chains, requiredStylePoints, and requireResource policy).
 * Strict {@code cost { ... }} root block only.
 */
@HnsComponent(
        value = "cost",
        targets = {Ability.class},
        scope = PropertyScope.ROOT_ONLY,
        allowDynamicKeys = true
)
public class AbilityActivationComponent implements ScriptComponent {

    private int cooldownTicks;
    private int requiredStylePoints;
    private ResourceCostSpec costSpec;

    public AbilityActivationComponent() {
        this.costSpec = ResourceCostSpec.EMPTY;
    }

    public AbilityActivationComponent(
            int cooldownTicks,
            int requiredStylePoints,
            @Nullable ResourceCostSpec costSpec
    ) {
        this.cooldownTicks = Math.max(0, cooldownTicks);
        this.requiredStylePoints = Math.max(0, requiredStylePoints);
        this.costSpec = costSpec != null ? costSpec : ResourceCostSpec.EMPTY;
    }

    @HnsPostLoad
    private void onLoad(@Nullable ScriptableObject owner, @Nullable JsonElement element) {
        if (element == null || !element.isJsonObject()) {
            return;
        }
        JsonObject costObj = element.getAsJsonObject();
        ResourceCostSpec parsedCostSpec = ResourceCostSpec.fromCostJson(costObj);

        int cooldown = readInt(0, costObj, "cooldownTicks");
        boolean isExplicitUltimate = (owner instanceof Ability ability && ability.getType() == AbilityType.ULTIMATE);
        int defaultStyle = isExplicitUltimate ? 100 : 0;

        int parsedStyleFromCost = parsedCostSpec.extractStyleCost();
        int fallbackStyle = parsedStyleFromCost > 0 ? parsedStyleFromCost : defaultStyle;
        int resolvedStyle = readInt(fallbackStyle, costObj, "requiredStylePoints");
        this.cooldownTicks = Math.max(0, cooldown);
        this.requiredStylePoints = Math.max(0, resolvedStyle);
        this.costSpec = parsedCostSpec != null ? parsedCostSpec : ResourceCostSpec.EMPTY;
    }

    public ResourceCostSpec getCostSpec() {
        return this.costSpec != null ? this.costSpec : ResourceCostSpec.EMPTY;
    }

    @Override
    public String getComponentId() {
        return "cost";
    }

    public int getCooldownTicks() {
        return this.cooldownTicks;
    }

    public int getRequiredStylePoints() {
        return this.requiredStylePoints;
    }

    public double getEnergyCost() {
        return getCostSpec().extractEnergyCost();
    }

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof Ability ability) {
            if (this.cooldownTicks > 0) {
                ability.setCooldownTicks(this.cooldownTicks);
            }
            ability.setRequiredStylePoints(this.requiredStylePoints);
            ability.setCostSpec(getCostSpec());
        }
    }

    private static int readInt(int fallbackValue, @Nullable JsonObject source, String key) {
        if (source != null && source.has(key) && !source.get(key).isJsonNull()) {
            JsonElement elem = source.get(key);
            if (elem.isJsonPrimitive() && elem.getAsJsonPrimitive().isNumber()) {
                return elem.getAsInt();
            }
        }
        return fallbackValue;
    }
}

