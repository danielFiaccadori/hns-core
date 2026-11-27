package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.enums.ResourceHudType;
import org.jetbrains.annotations.Nullable;

/**
 * Immutable declarative configuration extracted from a resource's {@code hud { ... }} block.
 * Controls archetype ({@link ResourceHudType}), modular pill subdivision, tint color, fade delay, and stack order.
 */
public record ResourceHudConfig(
        ResourceHudType type,
        int pills,
        int segmentsPerPill,
        int colorRgb,
        long fadeOutDelayMs,
        int order
) {

    public static final int DEFAULT_COLOR_RGB = 0xB21AFF;
    public static final long DEFAULT_FADE_DELAY_MS = 5000L;

    public ResourceHudConfig {
        type = type != null ? type : ResourceHudType.NONE;
        pills = Math.clamp(pills, 1, 20);
        segmentsPerPill = Math.clamp(segmentsPerPill, 1, 10);
        colorRgb = colorRgb & 0xFFFFFF;
        fadeOutDelayMs = Math.max(0L, fadeOutDelayMs);
    }

    public static ResourceHudConfig none() {
        return new ResourceHudConfig(ResourceHudType.NONE, 5, 2, DEFAULT_COLOR_RGB, DEFAULT_FADE_DELAY_MS, 10);
    }

    public static ResourceHudConfig defaultEnergy() {
        return new ResourceHudConfig(ResourceHudType.PILLS, 5, 2, DEFAULT_COLOR_RGB, DEFAULT_FADE_DELAY_MS, 0);
    }

    public float redFactor() {
        return ((this.colorRgb >> 16) & 0xFF) / 255.0f;
    }

    public float greenFactor() {
        return ((this.colorRgb >> 8) & 0xFF) / 255.0f;
    }

    public float blueFactor() {
        return (this.colorRgb & 0xFF) / 255.0f;
    }

    /**
     * Parses a {@link ResourceHudConfig} from a resource's {@code hud { ... }} JSON block.
     *
     * @param hudObj      Parsed {@code hud} JSON object (may be {@code null}).
     * @param defaultType Fallback archetype when {@code type} / {@code renderer} is omitted.
     * @param defaultOrder Fallback stack order when {@code order} is omitted.
     * @return Immutable {@link ResourceHudConfig}.
     */
    public static ResourceHudConfig fromHudObject(
            @Nullable JsonObject hudObj,
            ResourceHudType defaultType,
            int defaultOrder
    ) {
        if (hudObj == null) {
            return new ResourceHudConfig(defaultType, 5, 2, DEFAULT_COLOR_RGB, DEFAULT_FADE_DELAY_MS, defaultOrder);
        }

        String rawType = readString(hudObj, "type", "renderer", "style");
        ResourceHudType type = ResourceHudType.fromString(rawType, defaultType);

        int pills = readInt(hudObj, 5, "pills", "pillCount", "pill_count");
        int segmentsPerPill = readInt(hudObj, 2, "segmentsPerPill", "segments_per_pill", "segments");
        int colorRgb = parseHexColor(readString(hudObj, "color", "tint", "hexColor"), DEFAULT_COLOR_RGB);
        long fadeDelay = Math.max(0L, readLong(hudObj, DEFAULT_FADE_DELAY_MS, "fadeOutDelayMs", "fade_out_delay_ms"));
        int order = readInt(hudObj, defaultOrder, "order", "priority");

        return new ResourceHudConfig(type, pills, segmentsPerPill, colorRgb, fadeDelay, order);
    }

    /**
     * Parses a hex RGB string such as {@code "#FFD700"} or {@code "0xB21AFF"} into a 24-bit integer.
     */
    public static int parseHexColor(@Nullable String raw, int fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback & 0xFFFFFF;
        }
        String clean = raw.trim();
        if (clean.startsWith("#")) {
            clean = clean.substring(1);
        } else if (clean.startsWith("0x") || clean.startsWith("0X")) {
            clean = clean.substring(2);
        }
        try {
            return Integer.parseInt(clean, 16) & 0xFFFFFF;
        } catch (NumberFormatException ignored) {
            return fallback & 0xFFFFFF;
        }
    }

    @Nullable
    private static String readString(JsonObject obj, String... keys) {
        for (String key : keys) {
            JsonElement el = obj.get(key);
            if (el != null && el.isJsonPrimitive()) {
                String val = el.getAsString();
                if (val != null && !val.isBlank()) {
                    return val.trim();
                }
            }
        }
        return null;
    }

    private static int readInt(JsonObject obj, int fallback, String... keys) {
        for (String key : keys) {
            JsonElement el = obj.get(key);
            if (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) {
                return el.getAsInt();
            }
        }
        return fallback;
    }

    private static long readLong(JsonObject obj, long fallback, String... keys) {
        for (String key : keys) {
            JsonElement el = obj.get(key);
            if (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) {
                return el.getAsLong();
            }
        }
        return fallback;
    }
}
