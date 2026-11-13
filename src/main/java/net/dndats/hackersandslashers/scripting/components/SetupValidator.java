package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * Stateless utility helper for enforcing constructor ({@code setup}) contracts on {@code ScriptableObject} definitions.
 */
public final class SetupValidator {

    private SetupValidator() {
    }

    /**
     * Extracts and validates the mandatory {@code setup} block from a root JSON object.
     *
     * @param rootJson   The root JSON object of the scriptable object.
     * @param objectType Human-readable type name for error diagnostics.
     * @return The validated {@code setup} {@link JsonObject}.
     * @throws IllegalArgumentException If the {@code setup} block is missing or not a JSON object.
     */
    public static JsonObject requireSetupBlock(JsonObject rootJson, String objectType) {
        if (rootJson == null || !rootJson.has("setup") || !rootJson.get("setup").isJsonObject()) {
            throw new IllegalArgumentException(
                    "Missing required 'setup' constructor block in " + objectType + "."
            );
        }
        return rootJson.getAsJsonObject("setup");
    }

    /**
     * Validates that a non-blank string field exists in the {@code setup} block.
     *
     * @param setup      The setup JSON object.
     * @param fieldName  The required property key.
     * @param objectType Human-readable type name for error diagnostics.
     * @return The trimmed string value.
     */
    public static String requireNonBlankString(JsonObject setup, String fieldName, String objectType) {
        if (!setup.has(fieldName) || setup.get(fieldName).isJsonNull()) {
            throw new IllegalArgumentException(
                    "Missing required setup field '" + fieldName + "' in " + objectType + "."
            );
        }
        String value = setup.get(fieldName).getAsString();
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    "Setup field '" + fieldName + "' cannot be blank in " + objectType + "."
            );
        }
        return value.trim();
    }

    /**
     * Validates that a non-blank string field exists under any of the supplied alias keys.
     *
     * @param setup      The setup JSON object.
     * @param objectType Human-readable type name for error diagnostics.
     * @param keys       Candidate key names in priority order.
     * @return The trimmed string value.
     */
    public static String requireAnyNonBlankString(JsonObject setup, String objectType, String... keys) {
        for (String key : keys) {
            if (setup.has(key) && !setup.get(key).isJsonNull()) {
                String value = setup.get(key).getAsString();
                if (value != null && !value.isBlank()) {
                    return value.trim();
                }
            }
        }
        throw new IllegalArgumentException(
                "Missing required setup field '" + String.join("' or '", keys) + "' in " + objectType + "."
        );
    }

    /**
     * Validates that a required object block exists in the {@code setup} block.
     *
     * @param setup      The setup JSON object.
     * @param fieldName  The required property key.
     * @param objectType Human-readable type name for error diagnostics.
     * @return The nested {@link JsonObject}.
     */
    public static JsonObject requireObject(JsonObject setup, String fieldName, String objectType) {
        if (!setup.has(fieldName) || !setup.get(fieldName).isJsonObject()) {
            throw new IllegalArgumentException(
                    "Missing required setup object '" + fieldName + "' in " + objectType + "."
            );
        }
        return setup.getAsJsonObject(fieldName);
    }

    /**
     * Validates that a required array exists in the {@code setup} block.
     *
     * @param setup      The setup JSON object.
     * @param fieldName  The required property key.
     * @param objectType Human-readable type name for error diagnostics.
     * @return The nested {@link JsonArray}.
     */
    public static JsonArray requireArray(JsonObject setup, String fieldName, String objectType) {
        if (!setup.has(fieldName) || !setup.get(fieldName).isJsonArray()) {
            throw new IllegalArgumentException(
                    "Missing required setup array '" + fieldName + "' in " + objectType + "."
            );
        }
        return setup.getAsJsonArray(fieldName);
    }

    /**
     * Validates that a required integer field exists in the {@code setup} block.
     *
     * @param setup      The setup JSON object.
     * @param fieldName  The required property key.
     * @param objectType Human-readable type name for error diagnostics.
     * @return The integer value.
     */
    public static int requireInt(JsonObject setup, String fieldName, String objectType) {
        if (!setup.has(fieldName) || setup.get(fieldName).isJsonNull()) {
            throw new IllegalArgumentException(
                    "Missing required setup integer '" + fieldName + "' in " + objectType + "."
            );
        }
        JsonElement elem = setup.get(fieldName);
        if (!elem.isJsonPrimitive() || !elem.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException(
                    "Setup field '" + fieldName + "' must be a number in " + objectType + "."
            );
        }
        return elem.getAsInt();
    }

    /**
     * Validates that a key is explicitly declared in {@code setup} (allowing {@code null} as its value).
     *
     * @param setup      The setup JSON object.
     * @param objectType Human-readable type name for error diagnostics.
     * @param keys       Candidate key names.
     */
    public static void requireKeyPresent(JsonObject setup, String objectType, String... keys) {
        for (String key : keys) {
            if (setup.has(key)) {
                return;
            }
        }
        throw new IllegalArgumentException(
                "Missing required setup key '" + String.join("' or '", keys) + "' in " + objectType + " (value may be null)."
        );
    }
}

