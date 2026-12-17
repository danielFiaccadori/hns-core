package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.loaders.AnimatableChannelLoader;
import net.dndats.hnscript.utils.FancyPathParser;
import net.minecraft.resources.ResourceLocation;

/**
 * Configuration for data-driven physics sparks emitted during attacks, parries, or weapon swings.
 */
public class TrailSparkConfig {
    public final ResourceLocation texture;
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
    public final VfxRenderParameters renderParameters;

    /**
     * Constructs a full spark emission configuration backed by shared {@link VfxRenderParameters}.
     */
    public TrailSparkConfig(
            ResourceLocation texture,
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
            VfxRenderParameters renderParameters
    ) {
        this.texture = texture;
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
        this.renderParameters = renderParameters != null
                ? renderParameters
                : VfxRenderParameters.defaults(AnimatableChannelLoader.DEFAULT_FADE_OUT_ID);
    }

    /**
     * Serializes this spark configuration to JSON.
     */
    public JsonObject toJson() {
        JsonObject obj = new JsonObject();
        if (texture != null) obj.addProperty("texture", texture.toString());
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

        obj.add("renderParameters", renderParameters.toJson());
        return obj;
    }

    /**
     * Parses spark emitter configuration from JSON, inheriting {@link VfxRenderParameters} from {@code parent}.
     */
    public static TrailSparkConfig parseWithParent(JsonObject obj, TrailLayer parent) {
        ResourceLocation parsedTex = obj.has("texture")
                ? FancyPathParser.parseLocation(obj.get("texture").getAsString())
                : null;
        ResourceLocation texture = parsedTex != null
                ? parsedTex
                : ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/particle/attack_spark.png");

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

        VfxRenderParameters parentParams = parent != null
                ? parent.getRenderParameters()
                : VfxRenderParameters.defaults("hackersandslashers:additive_fade_out");
        VfxRenderParameters renderParams = VfxRenderParameters.fromContainerJson(obj, parentParams);

        return new TrailSparkConfig(
                texture,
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
                renderParams
        );
    }
}
