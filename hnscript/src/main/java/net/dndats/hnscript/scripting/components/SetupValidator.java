package net.dndats.hnscript.scripting.components;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public final class SetupValidator {

    private SetupValidator() {
    }

    public static JsonObject requireSetupBlock(JsonObject rootJson, String objectType) {
        if (rootJson == null || !rootJson.has("setup") || !rootJson.get("setup").isJsonObject()) {
            throw new IllegalArgumentException(
                    "Missing required 'setup' constructor block in " + objectType + "."
            );
        }
        return rootJson.getAsJsonObject("setup");
    }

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

    public static JsonObject requireObject(JsonObject setup, String fieldName, String objectType) {
        if (!setup.has(fieldName) || !setup.get(fieldName).isJsonObject()) {
            throw new IllegalArgumentException(
                    "Missing required setup object '" + fieldName + "' in " + objectType + "."
            );
        }
        return setup.getAsJsonObject(fieldName);
    }

    public static JsonArray requireArray(JsonObject setup, String fieldName, String objectType) {
        if (!setup.has(fieldName) || !setup.get(fieldName).isJsonArray()) {
            throw new IllegalArgumentException(
                    "Missing required setup array '" + fieldName + "' in " + objectType + "."
            );
        }
        return setup.getAsJsonArray(fieldName);
    }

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

