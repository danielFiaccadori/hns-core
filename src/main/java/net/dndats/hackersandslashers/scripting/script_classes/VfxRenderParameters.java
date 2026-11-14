package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.enums.VfxBlendMode;
import net.dndats.hackersandslashers.scripting.enums.VfxEaseMode;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;

/**
 * Shared visual rendering configuration centralized inside {@code renderParameters { ... }} blocks
 * across trails, envelopments, world VFX entities, and player-attached Blockbench VFX models.
 * Keeps effect-specific lifecycle and transform settings separate from pipeline/shading properties.
 */
public class VfxRenderParameters {

    private static final TrailColor NEUTRAL_COLOR = new TrailColor(List.of(-1), 0.0f, null, null, null);

    private final VfxBlendMode blendMode;
    private final VfxEaseMode easeMode;
    private final float opacity;
    private final boolean emissive;
    private final boolean cull;
    private final float fadeIn;
    private final float fadeOut;
    private final float startScale;
    private final float endScale;
    @Nullable
    private final TrailColor color;
    @Nullable
    private final TrailLayer.TrailDistortionConfig distortion;

    /**
     * Constructs an immutable {@link VfxRenderParameters} instance.
     */
    public VfxRenderParameters(
            VfxBlendMode blendMode,
            VfxEaseMode easeMode,
            float opacity,
            boolean emissive,
            boolean cull,
            float fadeIn,
            float fadeOut,
            float startScale,
            float endScale,
            @Nullable TrailColor color,
            @Nullable TrailLayer.TrailDistortionConfig distortion
    ) {
        this.blendMode = blendMode != null ? blendMode : VfxBlendMode.TRANSLUCENT;
        this.easeMode = easeMode != null ? easeMode : VfxEaseMode.FADE;
        this.opacity = Math.max(0.0f, Math.min(1.0f, opacity));
        this.emissive = emissive;
        this.cull = cull;
        this.fadeIn = Math.max(0.0f, fadeIn);
        this.fadeOut = fadeOut;
        this.startScale = startScale;
        this.endScale = endScale;
        this.color = color;
        this.distortion = distortion;
    }

    /**
     * Returns default render parameters using the specified fallback ease curve.
     */
    public static VfxRenderParameters defaults(VfxEaseMode defaultEaseMode) {
        return new VfxRenderParameters(
                VfxBlendMode.TRANSLUCENT,
                defaultEaseMode != null ? defaultEaseMode : VfxEaseMode.FADE,
                1.0f,
                true,
                false,
                0.0f,
                -1.0f,
                1.0f,
                1.0f,
                null,
                null
        );
    }

    /**
     * Returns default render parameters with {@link VfxEaseMode#FADE}.
     */
    public static VfxRenderParameters defaults() {
        return defaults(VfxEaseMode.FADE);
    }

    /**
     * Extracts and parses a {@code renderParameters { ... }} child block from a parent JSON object
     * (such as a trail layer definition or VFX action payload).
     *
     * @param container Enclosing JSON object expected to contain {@code renderParameters}.
     * @param defaultEaseMode Ease curve used when {@code easeMode} is omitted.
     * @return Parsed render parameters, or defaults if no {@code renderParameters} block exists.
     */
    public static VfxRenderParameters fromContainerJson(@Nullable JsonObject container, VfxEaseMode defaultEaseMode) {
        return fromContainerJson(container, defaults(defaultEaseMode));
    }

    /**
     * Extracts and parses a {@code renderParameters { ... }} child block from a parent JSON object,
     * inheriting any unspecified properties from {@code parentDefaults}.
     *
     * @param container Enclosing JSON object.
     * @param parentDefaults Parent defaults to inherit when keys are omitted.
     * @return Parsed render parameters.
     */
    public static VfxRenderParameters fromContainerJson(@Nullable JsonObject container, VfxRenderParameters parentDefaults) {
        VfxRenderParameters base = parentDefaults != null ? parentDefaults : defaults();
        if (container != null && container.has("renderParameters") && container.get("renderParameters").isJsonObject()) {
            return fromBlockJson(container.getAsJsonObject("renderParameters"), base);
        }
        return base;
    }

    /**
     * Parses a standalone {@code renderParameters} JSON object using {@link VfxEaseMode#FADE} as fallback ease mode.
     *
     * @param obj The {@code renderParameters} JSON object.
     * @return Parsed render parameters.
     */
    public static VfxRenderParameters fromBlockJson(@Nullable JsonObject obj) {
        return fromBlockJson(obj, defaults());
    }

    /**
     * Parses a standalone {@code renderParameters} JSON object using {@code defaultEaseMode} as fallback.
     *
     * @param obj The {@code renderParameters} JSON object.
     * @param defaultEaseMode Ease curve used when {@code easeMode} is omitted.
     * @return Parsed render parameters.
     */
    public static VfxRenderParameters fromBlockJson(@Nullable JsonObject obj, VfxEaseMode defaultEaseMode) {
        return fromBlockJson(obj, defaults(defaultEaseMode));
    }

    /**
     * Parses a standalone {@code renderParameters} JSON object, inheriting unspecified fields from {@code base}.
     *
     * @param obj The {@code renderParameters} JSON object.
     * @param base Inherited base values.
     * @return Parsed render parameters.
     */
    public static VfxRenderParameters fromBlockJson(@Nullable JsonObject obj, VfxRenderParameters base) {
        VfxRenderParameters fallback = base != null ? base : defaults();
        if (obj == null) {
            return fallback;
        }

        VfxBlendMode blendMode = obj.has("blendMode") && obj.get("blendMode").isJsonPrimitive()
                ? VfxBlendMode.fromString(obj.get("blendMode").getAsString(), fallback.blendMode)
                : fallback.blendMode;

        TrailLayer.TrailDistortionConfig distortion = fallback.distortion;
        if (obj.has("distortion") && obj.get("distortion").isJsonObject()) {
            distortion = TrailLayer.TrailDistortionConfig.fromJson(obj.getAsJsonObject("distortion"));
        } else if (blendMode.isDistortion() && distortion == null) {
            distortion = new TrailLayer.TrailDistortionConfig("haze", 1.0f);
            blendMode = VfxBlendMode.TRANSLUCENT;
        }

        VfxEaseMode easeMode = obj.has("easeMode") && obj.get("easeMode").isJsonPrimitive()
                ? VfxEaseMode.fromString(obj.get("easeMode").getAsString(), fallback.easeMode)
                : fallback.easeMode;

        float opacity = fallback.opacity;
        if (obj.has("opacity") && obj.get("opacity").isJsonPrimitive()) {
            opacity = obj.get("opacity").getAsFloat();
        } else if (obj.has("alpha") && obj.get("alpha").isJsonPrimitive()) {
            opacity = obj.get("alpha").getAsFloat();
        }

        boolean emissive = obj.has("emissive") && obj.get("emissive").isJsonPrimitive()
                ? obj.get("emissive").getAsBoolean()
                : fallback.emissive;

        boolean cull = obj.has("cull") && obj.get("cull").isJsonPrimitive()
                ? obj.get("cull").getAsBoolean()
                : fallback.cull;

        float fadeIn = obj.has("fadeIn") && obj.get("fadeIn").isJsonPrimitive()
                ? obj.get("fadeIn").getAsFloat()
                : fallback.fadeIn;

        float fadeOut = obj.has("fadeOut") && obj.get("fadeOut").isJsonPrimitive()
                ? obj.get("fadeOut").getAsFloat()
                : fallback.fadeOut;

        float startScale = obj.has("startScale") && obj.get("startScale").isJsonPrimitive()
                ? obj.get("startScale").getAsFloat()
                : fallback.startScale;

        float endScale = obj.has("endScale") && obj.get("endScale").isJsonPrimitive()
                ? obj.get("endScale").getAsFloat()
                : fallback.endScale;

        TrailColor color = obj.has("color") && !obj.get("color").isJsonNull()
                ? TrailColor.fromJson(obj.get("color"))
                : fallback.color;

        return new VfxRenderParameters(
                blendMode, easeMode, opacity, emissive, cull, fadeIn, fadeOut, startScale, endScale, color, distortion
        );
    }

    /**
     * Deep-merges two raw JSON objects representing parent and child containers that may both define
     * a nested {@code renderParameters} block (such as trail layer variants or first-person overrides).
     *
     * @param baseObj Parent JSON container.
     * @param overrideObj Child override JSON container.
     * @param excludedBaseKeys Keys on the parent to skip (e.g. {@code "variants"}, {@code "firstPerson"}).
     * @return Merged JSON object with child keys overriding parent keys and {@code renderParameters} deep-merged.
     */
    public static JsonObject mergeLayerContainers(
            JsonObject baseObj,
            JsonObject overrideObj,
            String... excludedBaseKeys
    ) {
        JsonObject merged = new JsonObject();
        for (Map.Entry<String, JsonElement> entry : baseObj.entrySet()) {
            if (!containsKey(entry.getKey(), excludedBaseKeys)) {
                merged.add(entry.getKey(), entry.getValue().deepCopy());
            }
        }
        for (Map.Entry<String, JsonElement> entry : overrideObj.entrySet()) {
            String key = entry.getKey();
            JsonElement val = entry.getValue();
            if ("renderParameters".equals(key) && val.isJsonObject()
                    && merged.has("renderParameters") && merged.get("renderParameters").isJsonObject()) {
                JsonObject mergedRender = merged.getAsJsonObject("renderParameters");
                for (Map.Entry<String, JsonElement> rpEntry : val.getAsJsonObject().entrySet()) {
                    mergedRender.add(rpEntry.getKey(), rpEntry.getValue().deepCopy());
                }
            } else {
                merged.add(key, val.deepCopy());
            }
        }
        return merged;
    }

    private static boolean containsKey(String candidate, String[] keys) {
        if (keys == null) {
            return false;
        }
        for (String key : keys) {
            if (candidate.equals(key)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Serializes this render parameter block to its {@link JsonObject} representation.
     */
    public JsonObject toJson() {
        JsonObject obj = new JsonObject();
        obj.addProperty("blendMode", this.blendMode.getId());
        obj.addProperty("easeMode", this.easeMode.getId());
        obj.addProperty("opacity", this.opacity);
        if (!this.emissive) {
            obj.addProperty("emissive", false);
        }
        if (this.cull) {
            obj.addProperty("cull", true);
        }
        if (this.fadeIn > 0.0f) {
            obj.addProperty("fadeIn", this.fadeIn);
        }
        if (this.fadeOut >= 0.0f) {
            obj.addProperty("fadeOut", this.fadeOut);
        }
        if (this.startScale != 1.0f) {
            obj.addProperty("startScale", this.startScale);
        }
        if (this.endScale != 1.0f) {
            obj.addProperty("endScale", this.endScale);
        }
        if (this.color != null) {
            obj.add("color", this.color.toJson());
        }
        if (this.distortion != null) {
            obj.add("distortion", this.distortion.toJson());
        }
        return obj;
    }

    /**
     * Returns a copy of these parameters with the specified distortion config applied.
     */
    public VfxRenderParameters withDistortion(@Nullable TrailLayer.TrailDistortionConfig distortion) {
        return new VfxRenderParameters(
                this.blendMode, this.easeMode, this.opacity, this.emissive, this.cull,
                this.fadeIn, this.fadeOut, this.startScale, this.endScale, this.color, distortion
        );
    }

    /**
     * Returns a copy of these parameters with color and opacity overridden.
     */
    public VfxRenderParameters withColorAndOpacity(@Nullable TrailColor color, float opacity) {
        return new VfxRenderParameters(
                this.blendMode, this.easeMode, opacity, this.emissive, this.cull,
                this.fadeIn, this.fadeOut, this.startScale, this.endScale, color, this.distortion
        );
    }

    /**
     * Computes tick-aware alpha modulation combining {@link #fadeIn}, {@link #fadeOut}, {@link #easeMode},
     * and {@link #opacity} (skipped for distortion passes unless handled in alpha blending).
     *
     * @param ageTicks Current age in fractional ticks.
     * @param durationTicks Total lifetime in ticks.
     * @return Final clamped alpha factor in [0.0, 1.0].
     */
    public float computeTickAlpha(float ageTicks, float durationTicks) {
        float safeDuration = Math.max(1.0f, durationTicks);
        float progress = Math.max(0.0f, Math.min(1.0f, ageTicks / safeDuration));

        float alpha = this.easeMode.computeAlpha(progress);

        if (this.fadeIn > 0.0f && ageTicks < this.fadeIn) {
            alpha *= Math.max(0.0f, Math.min(1.0f, ageTicks / this.fadeIn));
        }
        if (this.fadeOut > 0.0f) {
            float remaining = safeDuration - ageTicks;
            if (remaining < this.fadeOut) {
                alpha *= Math.max(0.0f, Math.min(1.0f, remaining / this.fadeOut));
            }
        } else if (this.fadeOut == 0.0f && ageTicks >= safeDuration) {
            alpha = 0.0f;
        }

        if (!hasDistortion()) {
            alpha *= this.opacity;
        }
        return Math.max(0.0f, Math.min(1.0f, alpha));
    }

    /**
     * Computes the effective uniform scale factor at normalized lifetime {@code progress}, combining
     * linear {@code startScale -> endScale} interpolation with {@link VfxEaseMode#computeScaleMultiplier(float)}.
     */
    public float computeModelScale(float progress) {
        float clamped = Math.max(0.0f, Math.min(1.0f, progress));
        float lerped = this.startScale + (this.endScale - this.startScale) * clamped;
        return lerped * this.easeMode.computeScaleMultiplier(clamped);
    }

    public VfxBlendMode getBlendMode() {
        return this.blendMode;
    }

    public VfxEaseMode getEaseMode() {
        return this.easeMode;
    }

    public float getOpacity() {
        return this.opacity;
    }

    public boolean isEmissive() {
        return this.emissive;
    }

    public boolean isCull() {
        return this.cull;
    }

    public float getFadeIn() {
        return this.fadeIn;
    }

    public float getFadeOut() {
        return this.fadeOut;
    }

    public float getStartScale() {
        return this.startScale;
    }

    public float getEndScale() {
        return this.endScale;
    }

    @Nullable
    public TrailColor getColor() {
        return this.color;
    }

    /**
     * @return The configured color descriptor, or a neutral white fallback if none was set.
     */
    public TrailColor getEffectiveColor() {
        return this.color != null ? this.color : NEUTRAL_COLOR;
    }

    @Nullable
    public TrailLayer.TrailDistortionConfig getDistortion() {
        return this.distortion;
    }

    /**
     * @return True when distortion settings or a distortion blend mode are active.
     */
    public boolean hasDistortion() {
        return this.distortion != null || this.blendMode.isDistortion();
    }
}

