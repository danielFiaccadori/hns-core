package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.client.effects.vfx.TrailSparkPhysics;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.utils.FancyPathParser;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

@HnsComponent(allowDynamicKeys = true)
public class TrailSparkConfig implements ScriptComponent {

    private static final ResourceLocation DEFAULT_SPARK_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/particle/attack_spark.png");
    private static final String DEFAULT_SPARK_CHANNELS_ID = "hackersandslashers:additive_fade_out";

    @HnsProperty(value = "strength", defaultDouble = TrailSparkPhysics.DEFAULT_STRENGTH)
    public float strength = TrailSparkPhysics.DEFAULT_STRENGTH;

    @HnsProperty(value = "lifetime", defaultInt = TrailSparkPhysics.DEFAULT_LIFETIME_TICKS)
    public int lifetime = TrailSparkPhysics.DEFAULT_LIFETIME_TICKS;

    @HnsProperty(value = "count", defaultInt = 5)
    public int count = 5;

    @HnsProperty(value = "spread", defaultDouble = 0.26)
    public float spread = 0.26f;

    @HnsProperty(value = "damping", defaultDouble = 0.84)
    public float damping = 0.84f;

    @HnsProperty(value = "gravity", defaultDouble = 0.015)
    public float gravity = 0.015f;

    public ResourceLocation texture = DEFAULT_SPARK_TEXTURE;
    public float baseScale = 1.0f;
    public VfxRenderParameters renderParameters = VfxRenderParameters.defaults(DEFAULT_SPARK_CHANNELS_ID);

    public TrailSparkConfig() {
    }

    public TrailSparkConfig(
            ResourceLocation texture,
            float strength,
            int lifetime,
            int count,
            float spread,
            float gravity,
            float damping,
            float baseScale,
            @Nullable VfxRenderParameters renderParameters
    ) {
        this.texture = texture != null ? texture : DEFAULT_SPARK_TEXTURE;
        this.strength = Math.max(0.0f, strength);
        this.lifetime = Math.max(1, lifetime);
        this.count = Math.max(0, count);
        this.spread = Math.max(0.0f, spread);
        this.gravity = gravity;
        this.damping = Math.clamp(damping, 0.05f, 0.99f);
        this.baseScale = Math.max(0.05f, baseScale);
        this.renderParameters = renderParameters != null
                ? renderParameters
                : VfxRenderParameters.defaults(DEFAULT_SPARK_CHANNELS_ID);
    }

    @HnsPostLoad
    protected void onLoad(@Nullable JsonObject obj) {
        this.strength = Math.max(0.0f, this.strength);
        this.lifetime = Math.max(1, this.lifetime);
        this.count = Math.max(0, this.count);
        this.spread = Math.max(0.0f, this.spread);
        this.damping = Math.clamp(this.damping, 0.05f, 0.99f);
        if (obj != null && obj.has("texture") && obj.get("texture").isJsonPrimitive()) {
            ResourceLocation parsed = FancyPathParser.parseLocation(obj.get("texture").getAsString());
            if (parsed != null) {
                this.texture = parsed;
            }
        }
        if (this.texture == null) {
            this.texture = DEFAULT_SPARK_TEXTURE;
        }
        if (this.renderParameters == null) {
            this.renderParameters = VfxRenderParameters.defaults(DEFAULT_SPARK_CHANNELS_ID);
        }
    }

    public TrailSparkConfig resolvedWithParent(@Nullable TrailLayer parent) {
        ResourceLocation resolvedTex = this.texture;
        if ((resolvedTex == null || resolvedTex.equals(DEFAULT_SPARK_TEXTURE))
                && parent != null && parent.getTextures() != null && !parent.getTextures().isEmpty()) {
            resolvedTex = parent.getTextures().get(0);
        }
        float resolvedScale = parent != null ? parent.getScaleMultiplierX() : this.baseScale;
        VfxRenderParameters resolvedRender = parent != null && parent.getRenderParameters() != null
                ? parent.getRenderParameters()
                : this.renderParameters;
        return new TrailSparkConfig(
                resolvedTex,
                this.strength,
                this.lifetime,
                this.count,
                this.spread,
                this.gravity,
                this.damping,
                resolvedScale,
                resolvedRender
        );
    }

    public JsonObject toJson() {
        JsonObject obj = new JsonObject();
        obj.addProperty("strength", strength);
        obj.addProperty("lifetime", lifetime);
        obj.addProperty("count", count);
        obj.addProperty("spread", spread);
        obj.addProperty("damping", damping);
        obj.addProperty("gravity", gravity);
        if (texture != null && !texture.equals(DEFAULT_SPARK_TEXTURE)) {
            obj.addProperty("texture", texture.toString());
        }
        if (renderParameters != null) {
            obj.add("renderParameters", renderParameters.toJson());
        }
        return obj;
    }

    public static TrailSparkConfig parseWithParent(JsonObject obj, @Nullable TrailLayer parent) {
        TrailSparkConfig config = HnsComponentSchema.of(TrailSparkConfig.class).instantiateAndPopulate(obj, null);

        ResourceLocation explicitTex = obj.has("texture") && obj.get("texture").isJsonPrimitive()
                ? FancyPathParser.parseLocation(obj.get("texture").getAsString())
                : null;
        ResourceLocation parentTex = (parent != null && parent.getTextures() != null && !parent.getTextures().isEmpty())
                ? parent.getTextures().get(0)
                : null;
        ResourceLocation resolvedTex = explicitTex != null
                ? explicitTex
                : (parentTex != null ? parentTex : DEFAULT_SPARK_TEXTURE);

        if (obj.has("lifetime") && obj.get("lifetime").isJsonArray() && !obj.get("lifetime").getAsJsonArray().isEmpty()) {
            JsonElement first = obj.get("lifetime").getAsJsonArray().get(0);
            if (first.isJsonPrimitive()) {
                config.lifetime = Math.max(1, first.getAsInt());
            }
        }

        VfxRenderParameters parentParams = parent != null
                ? parent.getRenderParameters()
                : VfxRenderParameters.defaults(DEFAULT_SPARK_CHANNELS_ID);
        VfxRenderParameters renderParams = VfxRenderParameters.fromContainerJson(obj, parentParams);

        float resolvedScale = parent != null ? parent.getScaleMultiplierX() : 1.0f;

        return new TrailSparkConfig(
                resolvedTex,
                config.strength,
                config.lifetime,
                config.count,
                config.spread,
                config.gravity,
                config.damping,
                resolvedScale,
                renderParams
        );
    }
}
