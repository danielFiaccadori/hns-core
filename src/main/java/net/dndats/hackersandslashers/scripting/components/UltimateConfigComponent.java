package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.ScriptableObject;
import net.dndats.hackersandslashers.scripting.script_classes.UltimateAbility;

/**
 * Component storing ultimate energy/style consumption and decay configuration.
 */
public class UltimateConfigComponent implements ScriptComponent {

    private final int requiredStylePoints;
    private final boolean consumeAllStyle;
    private final boolean freezeEnergyDecay;

    public UltimateConfigComponent(int requiredStylePoints, boolean consumeAllStyle, boolean freezeEnergyDecay) {
        this.requiredStylePoints = requiredStylePoints;
        this.consumeAllStyle = consumeAllStyle;
        this.freezeEnergyDecay = freezeEnergyDecay;
    }

    @Override
    public String getComponentId() {
        return "ultimate_config";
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

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof UltimateAbility ultimate) {
            ultimate.setRequiredStylePoints(this.requiredStylePoints);
            ultimate.setConsumeAllStyle(this.consumeAllStyle);
            ultimate.setFreezeEnergyDecay(this.freezeEnergyDecay);
        }
    }

    /**
     * Parses an {@link UltimateConfigComponent} from root-level or nested configuration keys.
     *
     * @param rootJson The root JSON object.
     * @return The parsed component, or null if no ultimate configuration keys exist.
     */
    public static UltimateConfigComponent fromRootJson(JsonObject rootJson) {
        if (rootJson == null) {
            return null;
        }

        boolean hasConfig = hasAny(rootJson,
                "requiredStylePoints", "required_style_points",
                "consumeAllStyle", "consume_all_style",
                "freezeEnergyDecay", "freeze_energy_decay");

        if (!hasConfig) {
            return null;
        }

        int requiredStylePoints = getInt(rootJson, 100, "requiredStylePoints", "required_style_points");
        boolean consumeAllStyle = getBoolean(rootJson, true, "consumeAllStyle", "consume_all_style");
        boolean freezeEnergyDecay = getBoolean(rootJson, true, "freezeEnergyDecay", "freeze_energy_decay");
        return new UltimateConfigComponent(requiredStylePoints, consumeAllStyle, freezeEnergyDecay);
    }

    private static boolean hasAny(JsonObject json, String... keys) {
        for (String key : keys) {
            if (json.has(key)) {
                return true;
            }
        }
        return false;
    }

    private static int getInt(JsonObject json, int defaultValue, String... keys) {
        for (String key : keys) {
            if (json.has(key) && !json.get(key).isJsonNull()) {
                JsonElement elem = json.get(key);
                if (elem.isJsonPrimitive() && elem.getAsJsonPrimitive().isNumber()) {
                    return elem.getAsInt();
                }
            }
        }
        return defaultValue;
    }

    private static boolean getBoolean(JsonObject json, boolean defaultValue, String... keys) {
        for (String key : keys) {
            if (json.has(key) && !json.get(key).isJsonNull()) {
                JsonElement elem = json.get(key);
                if (elem.isJsonPrimitive() && elem.getAsJsonPrimitive().isBoolean()) {
                    return elem.getAsBoolean();
                }
            }
        }
        return defaultValue;
    }
}

