package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

/**
 * Configuration for data-driven physics sparks emitted during attacks, parries, or weapon swings.
 */
public class TrailSparkConfig {
    public final ResourceLocation texture;
    public final String blendMode;
    public final int count;
    public final float speed;
    public final float spread;
    public final float gravity;
    public final float damping;
    public final float minLength;
    public final float maxLength;
    public final float minWidth;
    public final float maxWidth;
    public final long minLifetimeMs;
    public final long maxLifetimeMs;
    public final TrailColor color;
    public final String easeMode;

    /**
     * Constructs a full spark emission configuration.
     */
    public TrailSparkConfig(
            ResourceLocation texture,
            String blendMode,
            int count,
            float speed,
            float spread,
            float gravity,
            float damping,
            float minLength,
            float maxLength,
            float minWidth,
            float maxWidth,
            long minLifetimeMs,
            long maxLifetimeMs,
            TrailColor color,
            String easeMode
    ) {
        this.texture = texture;
        this.blendMode = blendMode;
        this.count = count;
        this.speed = speed;
        this.spread = spread;
        this.gravity = gravity;
        this.damping = damping;
        this.minLength = minLength;
        this.maxLength = maxLength;
        this.minWidth = minWidth;
        this.maxWidth = maxWidth;
        this.minLifetimeMs = minLifetimeMs;
        this.maxLifetimeMs = maxLifetimeMs;
        this.color = color;
        this.easeMode = easeMode;
    }

    /**
     * Serializes this spark configuration to JSON.
     *
     * @return The serialized {@link JsonObject}.
     */
    public JsonObject toJson() {
        JsonObject obj = new JsonObject();
        if (texture != null) obj.addProperty("texture", texture.toString());
        if (blendMode != null) obj.addProperty("blendMode", blendMode);
        obj.addProperty("count", count);
        obj.addProperty("speed", speed);
        obj.addProperty("spread", spread);
        obj.addProperty("gravity", gravity);
        obj.addProperty("damping", damping);

        if (minLength == maxLength) {
            obj.addProperty("length", minLength);
        } else {
            JsonArray lenArr = new JsonArray();
            lenArr.add(minLength);
            lenArr.add(maxLength);
            obj.add("length", lenArr);
        }

        if (minWidth == maxWidth) {
            obj.addProperty("width", minWidth);
        } else {
            JsonArray widArr = new JsonArray();
            widArr.add(minWidth);
            widArr.add(maxWidth);
            obj.add("width", widArr);
        }

        JsonArray lifeArr = new JsonArray();
        lifeArr.add(minLifetimeMs / 50.0f);
        lifeArr.add(maxLifetimeMs / 50.0f);
        obj.add("lifetime", lifeArr);

        if (color != null) obj.add("color", color.toJson());
        if (easeMode != null) obj.addProperty("easeMode", easeMode);
        return obj;
    }

    /**
     * Deserializes spark emitter configuration from JSON, inheriting missing values from the parent layer.
     *
     * @param obj The JSON object representing the spark settings.
     * @param parent The enclosing trail layer for fallback values.
     * @return The parsed {@link TrailSparkConfig}.
     */
    public static TrailSparkConfig fromJson(JsonObject obj, TrailLayer parent) {
        ResourceLocation texture = obj.has("texture")
                ? ResourceLocation.parse(obj.get("texture").getAsString())
                : ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/particle/attack_spark.png");

        String blendMode = obj.has("blendMode") ? obj.get("blendMode").getAsString() : "additive";
        int count = obj.has("count") ? obj.get("count").getAsInt() : 12;
        float speed = obj.has("speed") ? obj.get("speed").getAsFloat() : 0.6f;
        float spread = obj.has("spread") ? obj.get("spread").getAsFloat() : 0.6f;
        float gravity = obj.has("gravity") ? obj.get("gravity").getAsFloat() : 0.05f;
        float damping = obj.has("damping") ? obj.get("damping").getAsFloat() : 0.85f;

        float minLen = 0.5f;
        float maxLen = 0.5f;
        if (obj.has("length")) {
            JsonElement el = obj.get("length");
            if (el.isJsonArray()) {
                JsonArray arr = el.getAsJsonArray();
                minLen = arr.get(0).getAsFloat();
                maxLen = arr.size() > 1 ? arr.get(1).getAsFloat() : minLen;
            } else {
                minLen = maxLen = el.getAsFloat();
            }
        }

        float minWid = 0.08f;
        float maxWid = 0.08f;
        if (obj.has("width")) {
            JsonElement el = obj.get("width");
            if (el.isJsonArray()) {
                JsonArray arr = el.getAsJsonArray();
                minWid = arr.get(0).getAsFloat();
                maxWid = arr.size() > 1 ? arr.get(1).getAsFloat() : minWid;
            } else {
                minWid = maxWid = el.getAsFloat();
            }
        }

        long minLife = 10 * 50L;
        long maxLife = 10 * 50L;
        if (obj.has("lifetime")) {
            JsonElement el = obj.get("lifetime");
            if (el.isJsonArray()) {
                JsonArray arr = el.getAsJsonArray();
                float val1 = arr.get(0).getAsFloat();
                float val2 = arr.size() > 1 ? arr.get(1).getAsFloat() : val1;
                minLife = (long) (val1 > 50 ? val1 : val1 * 50L);
                maxLife = (long) (val2 > 50 ? val2 : val2 * 50L);
            } else {
                float val = el.getAsFloat();
                minLife = maxLife = (long) (val > 50 ? val : val * 50L);
            }
        }

        TrailColor color = obj.has("color")
                ? TrailColor.fromJson(obj.get("color"))
                : (parent != null ? parent.getColor() : null);

        String easeMode = obj.has("easeMode") ? obj.get("easeMode").getAsString() : "fade";

        return new TrailSparkConfig(
                texture,
                blendMode,
                count,
                speed,
                spread,
                gravity,
                damping,
                minLen,
                maxLen,
                minWid,
                maxWid,
                minLife,
                maxLife,
                color,
                easeMode
        );
    }
}
