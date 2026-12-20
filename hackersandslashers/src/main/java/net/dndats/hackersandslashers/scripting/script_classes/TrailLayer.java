package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.enums.VfxTransparencyModifier;
import net.dndats.hackersandslashers.scripting.loaders.AnimatableChannelLoader;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.utils.FancyPathParser;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents a configurable visual layer for weapon trails and combat particles.
 */
@HnsComponent(allowDynamicKeys = true)
public class TrailLayer implements ScriptComponent {

    /**
     * Configuration for animated particle spritesheets.
     */
    @HnsComponent(allowDynamicKeys = true)
    public static class TrailAnimationConfig {
        @HnsProperty("columns")
        public int columns = 1;
        @HnsProperty("rows")
        public int rows = 1;
        @HnsProperty("totalFrames")
        public int totalFrames = 0;
        @HnsProperty("interpolate")
        public boolean interpolate = false;

        public TrailAnimationConfig() {
        }

        public TrailAnimationConfig(int columns, int rows, int totalFrames, boolean interpolate) {
            this.columns = Math.max(1, columns);
            this.rows = Math.max(1, rows);
            this.totalFrames = totalFrames > 0 ? totalFrames : (this.columns * this.rows);
            this.interpolate = interpolate;
        }

        @HnsPostLoad
        protected void normalizeFrames() {
            this.columns = Math.max(1, this.columns);
            this.rows = Math.max(1, this.rows);
            if (this.totalFrames <= 0) {
                this.totalFrames = this.columns * this.rows;
            }
        }

        public JsonObject toJson() {
            JsonObject obj = new JsonObject();
            obj.addProperty("columns", columns);
            obj.addProperty("rows", rows);
            obj.addProperty("totalFrames", totalFrames);
            obj.addProperty("interpolate", interpolate);
            return obj;
        }
    }

    /**
     * Configuration for secondary particle emitters spawned along a trail or impact.
     */
    public static class TrailParticleConfig {
        public final ResourceLocation texture;
        public final VfxRenderParameters renderParameters;
        public final float durationMultiplier;
        public final float scaleMultiplier;
        public final float density;
        public final TrailAnimationConfig animation;

        public TrailParticleConfig(
                ResourceLocation texture,
                VfxRenderParameters renderParameters,
                float durationMultiplier,
                float scaleMultiplier,
                float density,
                TrailAnimationConfig animation
        ) {
            this.texture = texture;
            this.renderParameters = renderParameters != null ? renderParameters : VfxRenderParameters.defaults();
            this.durationMultiplier = durationMultiplier;
            this.scaleMultiplier = scaleMultiplier;
            this.density = density;
            this.animation = animation;
        }

        public JsonObject toJson() {
            JsonObject obj = new JsonObject();
            if (texture != null) obj.addProperty("texture", texture.toString());
            obj.add("renderParameters", renderParameters.toJson());
            obj.addProperty("durationMultiplier", durationMultiplier);
            obj.addProperty("scaleMultiplier", scaleMultiplier);
            obj.addProperty("density", density);
            if (animation != null) obj.add("animation", animation.toJson());
            return obj;
        }

        public VfxRenderParameters getRenderParameters() {
            return renderParameters;
        }

        public TrailAnimationConfig getAnimation() {
            return animation;
        }

        public static TrailParticleConfig parseWithParent(JsonObject obj, TrailLayer parent) {
            ResourceLocation texture = obj.has("texture")
                    ? FancyPathParser.parseLocation(obj.get("texture").getAsString())
                    : (parent.getTextures() != null && !parent.getTextures().isEmpty()
                            ? parent.getTextures().get(0)
                            : ResourceLocation.parse("minecraft:textures/particle/crit.png"));
            VfxRenderParameters renderParams = VfxRenderParameters.fromContainerJson(obj, parent.getRenderParameters());
            float durationMultiplier = obj.has("durationMultiplier")
                    ? obj.get("durationMultiplier").getAsFloat()
                    : parent.getDurationMultiplier();
            float scaleMultiplier = parent.getScaleMultiplierX();
            if (obj.has("scaleMultiplier")) {
                JsonElement scaleEl = obj.get("scaleMultiplier");
                if (scaleEl.isJsonArray() && !scaleEl.getAsJsonArray().isEmpty()) {
                    scaleMultiplier = scaleEl.getAsJsonArray().get(0).getAsFloat();
                } else if (scaleEl.isJsonPrimitive()) {
                    scaleMultiplier = scaleEl.getAsFloat();
                }
            }
            float density = obj.has("density") ? obj.get("density").getAsFloat() : 1.0f;
            TrailAnimationConfig animation = obj.has("animation")
                    ? HnsComponentSchema.of(TrailAnimationConfig.class)
                            .instantiateAndPopulate(obj.getAsJsonObject("animation"), null)
                    : parent.getAnimation();
            return new TrailParticleConfig(texture, renderParams, durationMultiplier, scaleMultiplier, density, animation);
        }
    }

    @HnsProperty(value = "id", defaultString = "base")
    private String id = "base";
    @HnsProperty(value = "textures", assetRef = true)
    private List<ResourceLocation> textures = new ArrayList<>();
    @HnsProperty("renderParameters")
    private VfxRenderParameters renderParameters = VfxRenderParameters.defaults(AnimatableChannelLoader.DEFAULT_SHRINK_FADE_OUT_ID);
    @HnsProperty(value = "durationMultiplier", defaultDouble = 1.0)
    private float durationMultiplier = 1.0f;
    @HnsProperty("condition")
    private String condition = null;
    private float scaleMultiplierX = 1.0f;
    private float scaleMultiplierZ = 1.0f;
    private List<TrailLayer> variants = null;
    @HnsProperty("animation")
    private TrailAnimationConfig animation = null;
    @HnsProperty(value = "airResistance", defaultDouble = 0.0)
    private float airResistance = 0.0f;
    @HnsProperty("momentum")
    private boolean forwardMomentum = false;
    private TrailParticleConfig particles;
    private TrailSparkConfig sparks;
    private TrailLayer firstPersonOverride;

    public TrailLayer() {
    }

    public TrailLayer(
            String id,
            List<ResourceLocation> textures,
            VfxRenderParameters renderParameters,
            float durationMultiplier,
            String condition,
            float scaleMultiplierX,
            float scaleMultiplierZ,
            List<TrailLayer> variants,
            TrailAnimationConfig animation,
            float airResistance,
            boolean forwardMomentum
    ) {
        this.id = id;
        this.textures = textures;
        this.renderParameters = renderParameters != null
                ? renderParameters
                : VfxRenderParameters.defaults(AnimatableChannelLoader.DEFAULT_SHRINK_FADE_OUT_ID);
        this.durationMultiplier = durationMultiplier;
        this.condition = condition;
        this.scaleMultiplierX = scaleMultiplierX;
        this.scaleMultiplierZ = scaleMultiplierZ;
        this.variants = variants;
        this.animation = animation;
        this.airResistance = airResistance;
        this.forwardMomentum = forwardMomentum;
    }

    public TrailLayer(
            String id,
            List<ResourceLocation> textures,
            VfxRenderParameters renderParameters,
            float durationMultiplier,
            String condition,
            float scaleMultiplierX,
            float scaleMultiplierZ,
            List<TrailLayer> variants,
            TrailAnimationConfig animation,
            float airResistance
    ) {
        this(id, textures, renderParameters, durationMultiplier, condition, scaleMultiplierX, scaleMultiplierZ, variants, animation, airResistance, false);
    }

    public JsonObject toJson() {
        JsonObject obj = new JsonObject();
        if (id != null) obj.addProperty("id", id);
        if (textures != null && !textures.isEmpty()) {
            JsonArray texArray = new JsonArray();
            for (ResourceLocation tex : textures) texArray.add(tex.toString());
            obj.add("textures", texArray);
        }
        obj.add("renderParameters", renderParameters.toJson());
        obj.addProperty("durationMultiplier", durationMultiplier);
        if (condition != null) obj.addProperty("condition", condition);
        if (scaleMultiplierX == scaleMultiplierZ) {
            obj.addProperty("scaleMultiplier", scaleMultiplierX);
        } else {
            JsonArray scaleArr = new JsonArray();
            scaleArr.add(scaleMultiplierX);
            scaleArr.add(scaleMultiplierZ);
            obj.add("scaleMultiplier", scaleArr);
        }
        if (variants != null && !variants.isEmpty()) {
            JsonArray varArray = new JsonArray();
            for (TrailLayer v : variants) varArray.add(v.toJson());
            obj.add("variants", varArray);
        }
        if (animation != null) {
            obj.add("animation", animation.toJson());
        }
        if (particles != null) {
            obj.add("particles", particles.toJson());
        }
        if (sparks != null) {
            obj.add("sparks", sparks.toJson());
        }
        if (firstPersonOverride != null) {
            obj.add("firstPerson", firstPersonOverride.toJson());
        }
        obj.addProperty("airResistance", airResistance);
        if (forwardMomentum) {
            obj.addProperty("momentum", true);
        }
        return obj;
    }

    public VfxRenderParameters getRenderParameters() {
        return renderParameters;
    }

    public VfxTransparencyModifier getTransparencyModifier() {
        return renderParameters.getTransparencyModifier();
    }

    public boolean hasTransparencyModifier() {
        return renderParameters.hasTransparencyModifier();
    }

    public void setParticles(TrailParticleConfig particles) {
        this.particles = particles;
    }

    public TrailParticleConfig getParticles() {
        return particles;
    }

    public void setSparks(TrailSparkConfig sparks) {
        this.sparks = sparks;
    }

    public TrailSparkConfig getSparks() {
        return sparks;
    }

    public void setFirstPersonOverride(TrailLayer firstPersonOverride) {
        this.firstPersonOverride = firstPersonOverride;
    }

    public TrailLayer getFirstPersonOverride() {
        return firstPersonOverride;
    }

    public TrailLayer getEffectiveLayer(boolean isFirstPerson) {
        if (isFirstPerson && firstPersonOverride != null) {
            return firstPersonOverride;
        }
        return this;
    }

    public TrailAnimationConfig getAnimation() {
        return animation;
    }

    public String getId() {
        return id;
    }

    public List<ResourceLocation> getTextures() {
        return textures;
    }

    public TrailColor getColor() {
        return renderParameters.getEffectiveColor();
    }

    public float getDurationMultiplier() {
        return durationMultiplier;
    }

    public String getCondition() {
        return condition;
    }

    public float getOpacity() {
        return renderParameters.getOpacity();
    }

    public float getScaleMultiplier() {
        return scaleMultiplierX;
    }

    public float getScaleMultiplierX() {
        return scaleMultiplierX;
    }

    public float getScaleMultiplierZ() {
        return scaleMultiplierZ;
    }

    public float getAirResistance() {
        return airResistance;
    }

    /**
     * @return True when thrust trail layers elongate/propel forward over their lifetime.
     */
    public boolean hasForwardMomentum() {
        return forwardMomentum;
    }

    public List<TrailLayer> getVariants() {
        return variants;
    }

    private boolean evaluateCondition(String cond, LivingEntity living, ItemStack weapon) {
        if (cond == null || cond.isEmpty()) {
            return true;
        }
        if (living != null && weapon != null) {
            try {
                Holder<Enchantment> holder = ItemHelper.getEnchantmentHolder(living.level(), cond);
                if (weapon.getEnchantmentLevel(holder) > 0) {
                    return true;
                }
            } catch (Exception ignored) {}
        }
        return false;
    }

    public TrailLayer resolveVariant(LivingEntity living, ItemStack weapon) {
        if (variants == null || variants.isEmpty()) {
            return evaluateCondition(this.condition, living, weapon) ? this : null;
        }

        for (TrailLayer variant : variants) {
            if (evaluateCondition(variant.getCondition(), living, weapon)) {
                return variant;
            }
        }

        return evaluateCondition(this.condition, living, weapon) ? this : null;
    }

    public TrailLayer resolveVariant(LivingEntity living, ItemStack weapon, boolean isFirstPerson) {
        TrailLayer resolved = resolveVariant(living, weapon);
        return resolved != null ? resolved.getEffectiveLayer(isFirstPerson) : null;
    }

    @HnsPostLoad
    private void onLoad(JsonObject obj) {
        if (obj == null) {
            return;
        }
        this.id = obj.has("id") ? obj.get("id").getAsString() : "base";

        this.textures = new ArrayList<>();
        if (obj.has("textures") && obj.get("textures").isJsonArray()) {
            for (JsonElement element : obj.getAsJsonArray("textures")) {
                ResourceLocation resolved = FancyPathParser.parseLocation(element.getAsString());
                if (resolved != null) {
                    this.textures.add(resolved);
                }
            }
        }

        this.renderParameters = VfxRenderParameters.fromContainerJson(
                obj, AnimatableChannelLoader.DEFAULT_SHRINK_FADE_OUT_ID
        );
        this.durationMultiplier = obj.has("durationMultiplier") ? obj.get("durationMultiplier").getAsFloat() : 1.0f;
        this.condition = obj.has("condition") ? obj.get("condition").getAsString() : null;

        this.scaleMultiplierX = 1.0f;
        this.scaleMultiplierZ = 1.0f;
        if (obj.has("scaleMultiplier")) {
            JsonElement scaleEl = obj.get("scaleMultiplier");
            if (scaleEl.isJsonArray()) {
                JsonArray scaleArr = scaleEl.getAsJsonArray();
                if (!scaleArr.isEmpty()) {
                    this.scaleMultiplierX = scaleArr.get(0).getAsFloat();
                    this.scaleMultiplierZ = scaleArr.size() > 1 ? scaleArr.get(1).getAsFloat() : this.scaleMultiplierX;
                }
            } else if (scaleEl.isJsonPrimitive()) {
                float val = scaleEl.getAsFloat();
                this.scaleMultiplierX = val;
                this.scaleMultiplierZ = val;
            }
        }

        HnsComponentSchema<TrailAnimationConfig> animSchema = HnsComponentSchema.of(TrailAnimationConfig.class);
        this.animation = obj.has("animation") && obj.get("animation").isJsonObject()
                ? animSchema.instantiateAndPopulate(obj.getAsJsonObject("animation"), null)
                : null;
        this.airResistance = obj.has("airResistance") ? obj.get("airResistance").getAsFloat() : 0.0f;
        this.forwardMomentum = obj.has("momentum") && obj.get("momentum").getAsBoolean();

        HnsComponentSchema<TrailLayer> layerSchema = HnsComponentSchema.of(TrailLayer.class);
        this.variants = null;
        if (obj.has("variants") && obj.get("variants").isJsonArray()) {
            this.variants = new ArrayList<>();
            for (JsonElement element : obj.getAsJsonArray("variants")) {
                if (element != null && element.isJsonObject()) {
                    JsonObject merged = VfxRenderParameters.mergeLayerContainers(
                            obj, element.getAsJsonObject(), "variants", "condition"
                    );
                    this.variants.add(layerSchema.instantiateAndPopulate(merged, null));
                }
            }
        }

        if (obj.has("firstPerson") && obj.get("firstPerson").isJsonObject()) {
            JsonObject mergedFp = VfxRenderParameters.mergeLayerContainers(
                    obj, obj.getAsJsonObject("firstPerson"), "firstPerson", "variants"
            );
            this.firstPersonOverride = layerSchema.instantiateAndPopulate(mergedFp, null);
        }

        if (obj.has("particles") && obj.get("particles").isJsonObject()) {
            this.particles = TrailParticleConfig.parseWithParent(obj.getAsJsonObject("particles"), this);
        }
        if (obj.has("sparks") && obj.get("sparks").isJsonObject()) {
            this.sparks = TrailSparkConfig.parseWithParent(obj.getAsJsonObject("sparks"), this);
        }
    }
}
