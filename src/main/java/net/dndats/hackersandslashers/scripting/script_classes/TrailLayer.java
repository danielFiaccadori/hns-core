package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * Represents a configurable visual layer for weapon trails and combat particles.
 */
public class TrailLayer {

    /**
     * Configuration for animated particle spritesheets.
     */
    public static class TrailAnimationConfig {
        public final int columns;
        public final int rows;
        public final int totalFrames;
        public final boolean interpolate;

        /**
         * Constructs a new spritesheet animation configuration.
         *
         * @param columns The number of columns in the spritesheet grid.
         * @param rows The number of rows in the spritesheet grid.
         * @param totalFrames The total active frames in the animation sequence.
         * @param interpolate Whether frames should smoothly interpolate UVs.
         */
        public TrailAnimationConfig(int columns, int rows, int totalFrames, boolean interpolate) {
            this.columns = Math.max(1, columns);
            this.rows = Math.max(1, rows);
            this.totalFrames = totalFrames > 0 ? totalFrames : (this.columns * this.rows);
            this.interpolate = interpolate;
        }

        /**
         * Serializes the animation configuration to a JSON object.
         *
         * @return The serialized {@link JsonObject}.
         */
        public JsonObject toJson() {
            JsonObject obj = new JsonObject();
            obj.addProperty("columns", columns);
            obj.addProperty("rows", rows);
            obj.addProperty("totalFrames", totalFrames);
            obj.addProperty("interpolate", interpolate);
            return obj;
        }

        /**
         * Deserializes a spritesheet animation configuration from JSON.
         *
         * @param obj The source JSON object.
         * @return The parsed {@link TrailAnimationConfig}, or null if object is null.
         */
        public static TrailAnimationConfig fromJson(JsonObject obj) {
            if (obj == null) return null;
            int columns = obj.has("columns") ? obj.get("columns").getAsInt() : 1;
            int rows = obj.has("rows") ? obj.get("rows").getAsInt() : 1;
            int totalFrames = obj.has("totalFrames") ? obj.get("totalFrames").getAsInt() : (columns * rows);
            boolean interpolate = obj.has("interpolate") && obj.get("interpolate").getAsBoolean();
            return new TrailAnimationConfig(columns, rows, totalFrames, interpolate);
        }
    }

    /**
     * Configuration for screen-space distortion and optical refraction.
     */
    public static class TrailDistortionConfig {
        public final String type;
        public final float intensity;

        /**
         * Constructs a new distortion configuration.
         *
         * @param type The distortion algorithm ("haze", "blur", "motion_blur").
         * @param intensity The distortion strength multiplier (default 1.0).
         */
        public TrailDistortionConfig(String type, float intensity) {
            this.type = (type != null && !type.isBlank()) ? type.toLowerCase() : "haze";
            this.intensity = intensity > 0.0f ? intensity : 1.0f;
        }

        /**
         * Serializes the distortion configuration to JSON.
         *
         * @return The serialized {@link JsonObject}.
         */
        public JsonObject toJson() {
            JsonObject obj = new JsonObject();
            obj.addProperty("type", type);
            obj.addProperty("intensity", intensity);
            return obj;
        }

        /**
         * Deserializes a distortion configuration from JSON.
         *
         * @param obj The source JSON object.
         * @return The parsed {@link TrailDistortionConfig}, or null if object is null.
         */
        public static TrailDistortionConfig fromJson(JsonObject obj) {
            if (obj == null) return null;
            String type = obj.has("type") ? obj.get("type").getAsString() : "haze";
            float intensity = obj.has("intensity") ? obj.get("intensity").getAsFloat() : 1.0f;
            return new TrailDistortionConfig(type, intensity);
        }

        public String getType() {
            return type;
        }

        public float getIntensity() {
            return intensity;
        }
    }

    /**
     * Configuration for secondary particle emitters spawned along a trail or impact.
     */
    public static class TrailParticleConfig {
        public final ResourceLocation texture;
        public final String blendMode;
        public final String easeMode;
        public final float durationMultiplier;
        public final float opacity;
        public final float scaleMultiplier;
        public final float density;
        public final TrailColor color;
        public final TrailAnimationConfig animation;

        /**
         * Backwards-compatible constructor without animation config.
         */
        public TrailParticleConfig(ResourceLocation texture, String blendMode, String easeMode, float durationMultiplier, float opacity, float scaleMultiplier, float density, TrailColor color) {
            this(texture, blendMode, easeMode, durationMultiplier, opacity, scaleMultiplier, density, color, null);
        }

        /**
         * Constructs a new particle emitter configuration with optional spritesheet animation.
         */
        public TrailParticleConfig(ResourceLocation texture, String blendMode, String easeMode, float durationMultiplier, float opacity, float scaleMultiplier, float density, TrailColor color, TrailAnimationConfig animation) {
            this.texture = texture;
            this.blendMode = blendMode;
            this.easeMode = easeMode;
            this.durationMultiplier = durationMultiplier;
            this.opacity = opacity;
            this.scaleMultiplier = scaleMultiplier;
            this.density = density;
            this.color = color;
            this.animation = animation;
        }

        /**
         * Serializes this particle configuration to JSON.
         *
         * @return The serialized {@link JsonObject}.
         */
        public JsonObject toJson() {
            JsonObject obj = new JsonObject();
            if (texture != null) obj.addProperty("texture", texture.toString());
            if (blendMode != null) obj.addProperty("blendMode", blendMode);
            if (easeMode != null) obj.addProperty("easeMode", easeMode);
            obj.addProperty("durationMultiplier", durationMultiplier);
            obj.addProperty("opacity", opacity);
            obj.addProperty("scaleMultiplier", scaleMultiplier);
            obj.addProperty("density", density);
            if (color != null) obj.add("color", color.toJson());
            if (animation != null) obj.add("animation", animation.toJson());
            return obj;
        }

        /**
         * @return The optional spritesheet animation configuration.
         */
        public TrailAnimationConfig getAnimation() {
            return animation;
        }

        /**
         * Deserializes particle emitter configuration from JSON, inheriting missing values from parent layer.
         *
         * @param obj The JSON object representing the particle settings.
         * @param parent The enclosing trail layer for fallback values.
         * @return The parsed {@link TrailParticleConfig}.
         */
        public static TrailParticleConfig fromJson(JsonObject obj, TrailLayer parent) {
            ResourceLocation texture = obj.has("texture") ? ResourceLocation.parse(obj.get("texture").getAsString()) : (parent.getTextures() != null && !parent.getTextures().isEmpty() ? parent.getTextures().get(0) : ResourceLocation.parse("minecraft:textures/particle/crit.png"));
            String blendMode = obj.has("blendMode") ? obj.get("blendMode").getAsString() : parent.getBlendMode();
            String easeMode = obj.has("easeMode") ? obj.get("easeMode").getAsString() : parent.getEaseMode();
            float durationMultiplier = obj.has("durationMultiplier") ? obj.get("durationMultiplier").getAsFloat() : parent.getDurationMultiplier();
            float opacity = obj.has("opacity") ? obj.get("opacity").getAsFloat() : parent.getOpacity();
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
            TrailColor color = obj.has("color") ? TrailColor.fromJson(obj.get("color")) : parent.getColor();
            TrailAnimationConfig animation = obj.has("animation") ? TrailAnimationConfig.fromJson(obj.getAsJsonObject("animation")) : (parent != null ? parent.getAnimation() : null);
            return new TrailParticleConfig(texture, blendMode, easeMode, durationMultiplier, opacity, scaleMultiplier, density, color, animation);
        }
    }

    private final String id;
    private final List<ResourceLocation> textures;
    private final String blendMode;
    private final TrailColor color;
    private final String easeMode;
    private final float durationMultiplier;
    private final String condition;
    private final float opacity;
    private final float scaleMultiplierX;
    private final float scaleMultiplierZ;
    private final List<TrailLayer> variants;
    private final TrailAnimationConfig animation;
    private final float airResistance;
    private TrailParticleConfig particles;
    private TrailSparkConfig sparks;
    private TrailDistortionConfig distortion;
    private TrailLayer firstPersonOverride;

    public TrailLayer(String id, List<ResourceLocation> textures, String blendMode, TrailColor color, String easeMode, float durationMultiplier, String condition, float opacity, float scaleMultiplier, List<TrailLayer> variants) {
        this(id, textures, blendMode, color, easeMode, durationMultiplier, condition, opacity, scaleMultiplier, scaleMultiplier, variants, null, 0.0f);
    }

    public TrailLayer(String id, List<ResourceLocation> textures, String blendMode, TrailColor color, String easeMode, float durationMultiplier, String condition, float opacity, float scaleMultiplierX, float scaleMultiplierZ, List<TrailLayer> variants) {
        this(id, textures, blendMode, color, easeMode, durationMultiplier, condition, opacity, scaleMultiplierX, scaleMultiplierZ, variants, null, 0.0f);
    }

    public TrailLayer(String id, List<ResourceLocation> textures, String blendMode, TrailColor color, String easeMode, float durationMultiplier, String condition, float opacity, float scaleMultiplierX, float scaleMultiplierZ, List<TrailLayer> variants, TrailAnimationConfig animation) {
        this(id, textures, blendMode, color, easeMode, durationMultiplier, condition, opacity, scaleMultiplierX, scaleMultiplierZ, variants, animation, 0.0f);
    }

    public TrailLayer(String id, List<ResourceLocation> textures, String blendMode, TrailColor color, String easeMode, float durationMultiplier, String condition, float opacity, float scaleMultiplierX, float scaleMultiplierZ, List<TrailLayer> variants, TrailAnimationConfig animation, float airResistance) {
        this.id = id;
        this.textures = textures;
        this.blendMode = blendMode;
        this.color = color;
        this.easeMode = easeMode;
        this.durationMultiplier = durationMultiplier;
        this.condition = condition;
        this.opacity = opacity;
        this.scaleMultiplierX = scaleMultiplierX;
        this.scaleMultiplierZ = scaleMultiplierZ;
        this.variants = variants;
        this.animation = animation;
        this.airResistance = airResistance;
    }

    /**
     * Serializes this layer to JSON.
     *
     * @return The serialized {@link JsonObject}.
     */
    public JsonObject toJson() {
        JsonObject obj = new JsonObject();
        if (id != null) obj.addProperty("id", id);
        if (textures != null && !textures.isEmpty()) {
            JsonArray texArray = new JsonArray();
            for (ResourceLocation tex : textures) texArray.add(tex.toString());
            obj.add("textures", texArray);
        }
        if (blendMode != null) obj.addProperty("blendMode", blendMode);
        if (color != null) obj.add("color", color.toJson());
        if (easeMode != null) obj.addProperty("easeMode", easeMode);
        obj.addProperty("durationMultiplier", durationMultiplier);
        if (condition != null) obj.addProperty("condition", condition);
        obj.addProperty("opacity", opacity);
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
        if (distortion != null) {
            obj.add("distortion", distortion.toJson());
        }
        if (firstPersonOverride != null) {
            obj.add("firstPerson", firstPersonOverride.toJson());
        }
        obj.addProperty("airResistance", airResistance);
        return obj;
    }

    /**
     * Attaches distortion settings to this layer.
     *
     * @param distortion The distortion configuration.
     */
    public void setDistortion(TrailDistortionConfig distortion) {
        this.distortion = distortion;
    }

    /**
     * @return The distortion configuration, or null if none defined.
     */
    public TrailDistortionConfig getDistortion() {
        return distortion;
    }

    /**
     * @return True if this layer has an active distortion configuration.
     */
    public boolean hasDistortion() {
        return distortion != null;
    }

    /**
     * Attaches secondary particle emission settings to this layer.
     *
     * @param particles The particle configuration.
     */
    public void setParticles(TrailParticleConfig particles) {
        this.particles = particles;
    }

    /**
     * @return The secondary particle configuration, or null if none defined.
     */
    public TrailParticleConfig getParticles() {
        return particles;
    }

    /**
     * Attaches spark emitter settings to this layer.
     *
     * @param sparks The spark configuration.
     */
    public void setSparks(TrailSparkConfig sparks) {
        this.sparks = sparks;
    }

    /**
     * @return The spark configuration, or null if none defined.
     */
    public TrailSparkConfig getSparks() {
        return sparks;
    }

    /**
     * Attaches first-person specific layer overrides.
     *
     * @param firstPersonOverride The layer containing first-person specific overrides.
     */
    public void setFirstPersonOverride(TrailLayer firstPersonOverride) {
        this.firstPersonOverride = firstPersonOverride;
    }

    /**
     * @return The first-person specific layer overrides, or null if none defined.
     */
    public TrailLayer getFirstPersonOverride() {
        return firstPersonOverride;
    }

    /**
     * Returns the effective trail layer taking first-person perspective into account.
     *
     * @param isFirstPerson Whether the local player is in first-person camera mode.
     * @return The overridden layer if in first-person and defined, otherwise this layer.
     */
    public TrailLayer getEffectiveLayer(boolean isFirstPerson) {
        if (isFirstPerson && firstPersonOverride != null) {
            return firstPersonOverride;
        }
        return this;
    }

    /**
     * @return The spritesheet animation configuration, or null if not animated.
     */
    public TrailAnimationConfig getAnimation() {
        return animation;
    }

    /**
     * @return The identifier of this layer.
     */
    public String getId() {
        return id;
    }

    /**
     * @return List of candidate textures for this layer.
     */
    public List<ResourceLocation> getTextures() {
        return textures;
    }

    /**
     * @return The blend mode for rendering this layer.
     */
    public String getBlendMode() {
        return blendMode;
    }

    /**
     * @return The color tint descriptor.
     */
    public TrailColor getColor() {
        return color;
    }

    /**
     * @return The easing animation profile.
     */
    public String getEaseMode() {
        return easeMode;
    }

    /**
     * @return The lifetime duration multiplier.
     */
    public float getDurationMultiplier() {
        return durationMultiplier;
    }

    /**
     * @return The condition string required to activate this layer.
     */
    public String getCondition() {
        return condition;
    }

    /**
     * @return The base opacity.
     */
    public float getOpacity() {
        return opacity;
    }

    /**
     * @return The primary scale multiplier.
     */
    public float getScaleMultiplier() {
        return scaleMultiplierX;
    }

    /**
     * @return Horizontal scale multiplier.
     */
    public float getScaleMultiplierX() {
        return scaleMultiplierX;
    }

    /**
     * @return Vertical/forward scale multiplier.
     */
    public float getScaleMultiplierZ() {
        return scaleMultiplierZ;
    }

    /**
     * @return The air resistance factor (0.0 = follows player position and yaw, 1.0 = fixed in world space).
     */
    public float getAirResistance() {
        return airResistance;
    }

    /**
     * @return Conditional variants of this layer.
     */
    public List<TrailLayer> getVariants() {
        return variants;
    }

    /**
     * Evaluates condition requirements such as active enchantments on weapon.
     *
     * @param cond Condition key/enchantment id.
     * @param living The entity using the weapon.
     * @param weapon The weapon stack.
     * @return True if condition criteria is met.
     */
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

    /**
     * Resolves matching variant for the given entity and weapon.
     *
     * @param living The attacking entity.
     * @param weapon The active weapon item.
     * @return The resolved matching {@link TrailLayer}, or null if requirements fail.
     */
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

    /**
     * Resolves matching variant for the given entity and weapon, factoring in first-person layer overrides.
     *
     * @param living The attacking entity.
     * @param weapon The active weapon item.
     * @param isFirstPerson Whether first-person layer overrides should be applied.
     * @return The resolved matching {@link TrailLayer}, or null if requirements fail.
     */
    public TrailLayer resolveVariant(LivingEntity living, ItemStack weapon, boolean isFirstPerson) {
        TrailLayer resolved = resolveVariant(living, weapon);
        return resolved != null ? resolved.getEffectiveLayer(isFirstPerson) : null;
    }

    /**
     * Deserializes a trail layer from JSON.
     *
     * @param obj Source JSON object.
     * @return The parsed {@link TrailLayer}.
     */
    public static TrailLayer fromJson(JsonObject obj) {
        String id = obj.has("id") ? obj.get("id").getAsString() : "base";
        
        List<ResourceLocation> textures = new ArrayList<>();
        if (obj.has("textures")) {
            JsonArray texArray = obj.getAsJsonArray("textures");
            for (JsonElement element : texArray) {
                textures.add(ResourceLocation.parse(element.getAsString()));
            }
        }

        String blendMode = obj.has("blendMode") ? obj.get("blendMode").getAsString() : "translucent";
        
        TrailDistortionConfig distortion = null;
        if (obj.has("distortion")) {
            distortion = TrailDistortionConfig.fromJson(obj.getAsJsonObject("distortion"));
        } else if ("distortion".equalsIgnoreCase(blendMode) || "refraction".equalsIgnoreCase(blendMode)) {
            // Backward-compatibility: auto-migrate legacy distortion blend mode to distortion parameter block
            distortion = new TrailDistortionConfig("haze", 1.0f);
            blendMode = "translucent";
        }
        
        JsonElement colorElement = obj.has("color") ? obj.get("color") : (obj.has("colorMultiplier") ? obj.get("colorMultiplier") : null);
        TrailColor color = colorElement != null ? TrailColor.fromJson(colorElement) : new TrailColor(List.of(-1), 0f, null, null, null);
        
        String easeMode = obj.has("easeMode") ? obj.get("easeMode").getAsString() : "shrink_and_fade";
        float durationMultiplier = obj.has("durationMultiplier") ? obj.get("durationMultiplier").getAsFloat() : 1.0f;
        String condition = obj.has("condition") ? obj.get("condition").getAsString() : null;
        float opacity = obj.has("opacity") ? obj.get("opacity").getAsFloat() : 1.0f;

        float scaleMultiplierX = 1.0f;
        float scaleMultiplierZ = 1.0f;
        if (obj.has("scaleMultiplier")) {
            JsonElement scaleEl = obj.get("scaleMultiplier");
            if (scaleEl.isJsonArray()) {
                JsonArray scaleArr = scaleEl.getAsJsonArray();
                if (!scaleArr.isEmpty()) {
                    scaleMultiplierX = scaleArr.get(0).getAsFloat();
                    scaleMultiplierZ = scaleArr.size() > 1 ? scaleArr.get(1).getAsFloat() : scaleMultiplierX;
                }
            } else if (scaleEl.isJsonPrimitive()) {
                float val = scaleEl.getAsFloat();
                scaleMultiplierX = val;
                scaleMultiplierZ = val;
            }
        }

        TrailAnimationConfig animation = obj.has("animation") ? TrailAnimationConfig.fromJson(obj.getAsJsonObject("animation")) : null;
        float airResistance = obj.has("airResistance") ? obj.get("airResistance").getAsFloat() : 0.0f;

        List<TrailLayer> variants = null;
        if (obj.has("variants")) {
            variants = new ArrayList<>();
            JsonArray varArray = obj.getAsJsonArray("variants");
            for (JsonElement element : varArray) {
                JsonObject varObj = element.getAsJsonObject();
                JsonObject merged = new JsonObject();
                // Inherit properties from base object
                for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                    if (!entry.getKey().equals("variants") && !entry.getKey().equals("condition")) {
                        merged.add(entry.getKey(), entry.getValue());
                    }
                }
                // Override with variant properties
                for (Map.Entry<String, JsonElement> entry : varObj.entrySet()) {
                    merged.add(entry.getKey(), entry.getValue());
                }
                variants.add(TrailLayer.fromJson(merged));
            }
        }

        TrailLayer firstPersonOverride = null;
        if (obj.has("firstPerson") && obj.get("firstPerson").isJsonObject()) {
            JsonObject fpObj = obj.getAsJsonObject("firstPerson");
            JsonObject mergedFp = new JsonObject();
            // Inherit properties from base object (excluding firstPerson and variants to avoid recursion)
            for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                if (!entry.getKey().equals("firstPerson") && !entry.getKey().equals("variants")) {
                    mergedFp.add(entry.getKey(), entry.getValue());
                }
            }
            // Override with firstPerson properties
            for (Map.Entry<String, JsonElement> entry : fpObj.entrySet()) {
                mergedFp.add(entry.getKey(), entry.getValue());
            }
            firstPersonOverride = TrailLayer.fromJson(mergedFp);
        }

        TrailLayer layer = new TrailLayer(id, textures, blendMode, color, easeMode, durationMultiplier, condition, opacity, scaleMultiplierX, scaleMultiplierZ, variants, animation, airResistance);
        if (distortion != null) {
            layer.setDistortion(distortion);
        }
        if (obj.has("particles")) {
            layer.setParticles(TrailParticleConfig.fromJson(obj.getAsJsonObject("particles"), layer));
        }
        if (obj.has("sparks")) {
            layer.setSparks(TrailSparkConfig.fromJson(obj.getAsJsonObject("sparks"), layer));
        }
        if (firstPersonOverride != null) {
            layer.setFirstPersonOverride(firstPersonOverride);
        }
        
        return layer;
    }
}

