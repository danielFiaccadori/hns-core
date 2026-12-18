package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.enums.VfxTransparencyModifier;
import net.dndats.hackersandslashers.scripting.loaders.AnimatableChannelLoader;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.utils.helper.ScriptIdHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import javax.annotation.Nullable;
import java.util.Map;

/**
 * Shared visual rendering configuration centralized inside {@code renderParameters { ... }} blocks
 * across trails, envelopments, world VFX entities, and player-attached Blockbench VFX models.
 * <p>
 * Blending and emission are driven dynamically over each effect's normalized lifetime by an
 * {@link AnimatableChannelProfile} ({@code alpha}, {@code additive}, {@code glow}, {@code scale}),
 * while {@link VfxTransparencyModifier} controls optional screen-space refraction or blur passes.
 */
@HnsComponent(allowDynamicKeys = true)
public class VfxRenderParameters {

    private static final TrailColor NEUTRAL_COLOR = new TrailColor(java.util.List.of(-1), 0.0f, null, null, null);

    @Nullable
    @HnsProperty(value = "channels", scriptRef = true)
    private final String channelsId;
    @Nullable
    private final AnimatableChannelProfile inlineChannels;
    @HnsProperty("transparencyModifier")
    private final VfxTransparencyModifier transparencyModifier;
    @HnsProperty("opacity")
    private final float opacity;
    @HnsProperty("cull")
    private final boolean cull;
    @HnsProperty("textureSmoothing")
    private final boolean textureSmoothing;
    @HnsProperty("fadeIn")
    private final float fadeIn;
    @HnsProperty("fadeOut")
    private final float fadeOut;
    @HnsProperty("startScale")
    private final float startScale;
    @HnsProperty("endScale")
    private final float endScale;
    @Nullable
    @HnsProperty("color")
    private final TrailColor color;

    /**
     * Constructs an immutable {@link VfxRenderParameters} instance with {@code textureSmoothing = false}.
     */
    public VfxRenderParameters(
            @Nullable String channelsId,
            @Nullable AnimatableChannelProfile inlineChannels,
            VfxTransparencyModifier transparencyModifier,
            float opacity,
            boolean cull,
            float fadeIn,
            float fadeOut,
            float startScale,
            float endScale,
            @Nullable TrailColor color
    ) {
        this(channelsId, inlineChannels, transparencyModifier, opacity, cull, false,
                fadeIn, fadeOut, startScale, endScale, color);
    }

    /**
     * Constructs an immutable {@link VfxRenderParameters} instance.
     */
    public VfxRenderParameters(
            @Nullable String channelsId,
            @Nullable AnimatableChannelProfile inlineChannels,
            VfxTransparencyModifier transparencyModifier,
            float opacity,
            boolean cull,
            boolean textureSmoothing,
            float fadeIn,
            float fadeOut,
            float startScale,
            float endScale,
            @Nullable TrailColor color
    ) {
        this.channelsId = (channelsId != null && !channelsId.isBlank()) ? channelsId.trim() : null;
        this.inlineChannels = (inlineChannels != null && !inlineChannels.isEmpty()) ? inlineChannels : null;
        this.transparencyModifier = transparencyModifier != null ? transparencyModifier : VfxTransparencyModifier.NONE;
        this.opacity = Math.max(0.0f, Math.min(1.0f, opacity));
        this.cull = cull;
        this.textureSmoothing = textureSmoothing;
        this.fadeIn = Math.max(0.0f, fadeIn);
        this.fadeOut = fadeOut;
        this.startScale = startScale;
        this.endScale = endScale;
        this.color = color;
    }

    /**
     * Returns default render parameters referencing the specified built-in or datapack channel preset ID.
     */
    public static VfxRenderParameters defaults(@Nullable String defaultChannelsId) {
        String resolvedId = (defaultChannelsId != null && !defaultChannelsId.isBlank())
                ? defaultChannelsId
                : AnimatableChannelLoader.DEFAULT_FADE_OUT_ID;
        return new VfxRenderParameters(
                resolvedId,
                null,
                VfxTransparencyModifier.NONE,
                1.0f,
                false,
                false,
                0.0f,
                -1.0f,
                1.0f,
                1.0f,
                null
        );
    }

    /**
     * Returns default render parameters with {@link AnimatableChannelLoader#DEFAULT_FADE_OUT_ID}.
     */
    public static VfxRenderParameters defaults() {
        return defaults(AnimatableChannelLoader.DEFAULT_FADE_OUT_ID);
    }

    /**
     * Extracts and parses a {@code renderParameters { ... }} child block from a parent JSON object,
     * falling back to {@code defaultChannelsId} when {@code channels} is omitted.
     */
    public static VfxRenderParameters fromContainerJson(@Nullable JsonObject container, @Nullable String defaultChannelsId) {
        return fromContainerJson(container, defaults(defaultChannelsId));
    }

    /**
     * Extracts and parses a {@code renderParameters { ... }} child block from a parent JSON object,
     * inheriting unspecified fields from {@code parentDefaults}.
     */
    public static VfxRenderParameters fromContainerJson(@Nullable JsonObject container, VfxRenderParameters parentDefaults) {
        VfxRenderParameters base = parentDefaults != null ? parentDefaults : defaults();
        if (container != null && container.has("renderParameters") && container.get("renderParameters").isJsonObject()) {
            return fromBlockJson(container.getAsJsonObject("renderParameters"), base);
        }
        return base;
    }

    /**
     * Parses a standalone {@code renderParameters} JSON object using {@link #defaults()}.
     */
    public static VfxRenderParameters fromBlockJson(@Nullable JsonObject obj) {
        return fromBlockJson(obj, defaults());
    }

    /**
     * Entry point for {@code HnsComponentSchema} instantiation from nested component blocks.
     */
    public static VfxRenderParameters fromJson(@Nullable JsonObject obj) {
        return fromBlockJson(obj, defaults());
    }

    /**
     * Parses a standalone {@code renderParameters} JSON object using {@code defaultChannelsId} as fallback.
     */
    public static VfxRenderParameters fromBlockJson(@Nullable JsonObject obj, @Nullable String defaultChannelsId) {
        return fromBlockJson(obj, defaults(defaultChannelsId));
    }

    /**
     * Parses a standalone {@code renderParameters} JSON object, inheriting unspecified fields from {@code base}.
     */
    public static VfxRenderParameters fromBlockJson(@Nullable JsonObject obj, VfxRenderParameters base) {
        VfxRenderParameters fallback = base != null ? base : defaults();
        if (obj == null) {
            return fallback;
        }

        String channelsId = fallback.channelsId;
        AnimatableChannelProfile inlineChannels = fallback.inlineChannels;
        if (obj.has("channels")) {
            JsonElement chEl = obj.get("channels");
            if (chEl.isJsonPrimitive()) {
                ResourceLocation resolved = ScriptIdHelper.resolveScriptId(chEl.getAsString());
                channelsId = resolved != null ? resolved.toString() : chEl.getAsString();
                inlineChannels = null;
            } else if (chEl.isJsonObject()) {
                JsonObject chObj = chEl.getAsJsonObject();
                if (chObj.has("id") && chObj.get("id").isJsonPrimitive()) {
                    ResourceLocation resolved = ScriptIdHelper.resolveScriptId(chObj.get("id").getAsString());
                    channelsId = resolved != null ? resolved.toString() : chObj.get("id").getAsString();
                    inlineChannels = null;
                }
                AnimatableChannelProfile parsedInline = HnsComponentSchema.of(AnimatableChannelProfile.class)
                        .instantiateAndPopulate(chObj, null);
                if (parsedInline != null && !parsedInline.isEmpty()) {
                    inlineChannels = fallback.inlineChannels != null
                            ? fallback.inlineChannels.mergeWith(parsedInline)
                            : parsedInline;
                }
            }
        }

        VfxTransparencyModifier modifier = fallback.transparencyModifier;
        if (obj.has("transparencyModifier") && obj.get("transparencyModifier").isJsonPrimitive()) {
            modifier = VfxTransparencyModifier.fromString(
                    obj.get("transparencyModifier").getAsString(), fallback.transparencyModifier
            );
        }

        float opacity = fallback.opacity;
        if (obj.has("opacity") && obj.get("opacity").isJsonPrimitive()) {
            opacity = obj.get("opacity").getAsFloat();
        } else if (obj.has("alpha") && obj.get("alpha").isJsonPrimitive()) {
            opacity = obj.get("alpha").getAsFloat();
        }

        boolean cull = obj.has("cull") && obj.get("cull").isJsonPrimitive()
                ? obj.get("cull").getAsBoolean()
                : fallback.cull;

        boolean textureSmoothing = obj.has("textureSmoothing") && obj.get("textureSmoothing").isJsonPrimitive()
                ? obj.get("textureSmoothing").getAsBoolean()
                : fallback.textureSmoothing;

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
                ? HnsComponentSchema.of(TrailColor.class).instantiateFromElement(obj.get("color"), null, null)
                : fallback.color;

        return new VfxRenderParameters(
                channelsId, inlineChannels, modifier, opacity, cull, textureSmoothing,
                fadeIn, fadeOut, startScale, endScale, color
        );
    }

    /**
     * Deep-merges two raw JSON objects representing parent and child containers that may both define
     * a nested {@code renderParameters} block (and optionally nested {@code channels} objects).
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
                    String rpKey = rpEntry.getKey();
                    JsonElement rpVal = rpEntry.getValue();
                    if ("channels".equals(rpKey) && rpVal.isJsonObject()
                            && mergedRender.has("channels") && mergedRender.get("channels").isJsonObject()) {
                        JsonObject mergedChannels = mergedRender.getAsJsonObject("channels");
                        for (Map.Entry<String, JsonElement> chEntry : rpVal.getAsJsonObject().entrySet()) {
                            mergedChannels.add(chEntry.getKey(), chEntry.getValue().deepCopy());
                        }
                    } else {
                        mergedRender.add(rpKey, rpVal.deepCopy());
                    }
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
        if (this.channelsId != null && this.inlineChannels == null) {
            obj.addProperty("channels", this.channelsId);
        } else if (this.inlineChannels != null && this.channelsId == null) {
            obj.add("channels", this.inlineChannels.toChannelsJson());
        } else if (this.channelsId != null) {
            // Merge resolved channels when both a base ID and inline overrides were specified
            obj.add("channels", resolveChannels().toChannelsJson());
        }
        if (this.transparencyModifier.isActive()) {
            obj.addProperty("transparencyModifier", this.transparencyModifier.getId());
        }
        obj.addProperty("opacity", this.opacity);
        if (this.cull) {
            obj.addProperty("cull", true);
        }
        if (this.textureSmoothing) {
            obj.addProperty("textureSmoothing", true);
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
        return obj;
    }

    /**
     * Returns a copy of these parameters with color and opacity overridden.
     */
    public VfxRenderParameters withColorAndOpacity(@Nullable TrailColor color, float opacity) {
        return new VfxRenderParameters(
                this.channelsId, this.inlineChannels, this.transparencyModifier, opacity, this.cull,
                this.textureSmoothing, this.fadeIn, this.fadeOut, this.startScale, this.endScale, color
        );
    }

    /**
     * Resolves the effective {@link AnimatableChannelProfile} dynamically from {@link AnimatableChannelLoader}
     * (supporting live hot-reload) merged with any inline channel track overrides.
     */
    public AnimatableChannelProfile resolveChannels() {
        AnimatableChannelProfile base = this.channelsId != null
                ? AnimatableChannelLoader.get(this.channelsId)
                : null;
        if (base == null && this.inlineChannels == null) {
            base = AnimatableChannelLoader.get(AnimatableChannelLoader.DEFAULT_FADE_OUT_ID);
        }
        if (base == null) {
            base = AnimatableChannelProfile.EMPTY;
        }
        return this.inlineChannels != null ? base.mergeWith(this.inlineChannels) : base;
    }

    /**
     * Samples the normalized lifetime alpha factor from channels (applying {@link #opacity} for non-refraction passes).
     */
    public float computeProgressAlpha(float progress) {
        float clamped = Mth.clamp(progress, 0.0f, 1.0f);
        float alpha = resolveChannels().sampleAlpha(clamped);
        if (!this.transparencyModifier.isActive()) {
            alpha *= this.opacity;
        }
        return Mth.clamp(alpha, 0.0f, 1.0f);
    }

    /**
     * Computes tick-aware alpha modulation combining channel alpha, optional tick-based {@link #fadeIn}/{@link #fadeOut},
     * and {@link #opacity} (skipped for active {@link VfxTransparencyModifier} passes whose opacity tints surface overlay).
     */
    public float computeTickAlpha(float ageTicks, float durationTicks) {
        float safeDuration = Math.max(1.0f, durationTicks);
        float progress = Mth.clamp(ageTicks / safeDuration, 0.0f, 1.0f);

        float alpha = resolveChannels().sampleAlpha(progress);

        if (this.fadeIn > 0.0f && ageTicks < this.fadeIn) {
            alpha *= Mth.clamp(ageTicks / this.fadeIn, 0.0f, 1.0f);
        }
        if (this.fadeOut > 0.0f) {
            float remaining = safeDuration - ageTicks;
            if (remaining < this.fadeOut) {
                alpha *= Mth.clamp(remaining / this.fadeOut, 0.0f, 1.0f);
            }
        } else if (this.fadeOut == 0.0f && ageTicks >= safeDuration) {
            alpha = 0.0f;
        }

        if (!this.transparencyModifier.isActive()) {
            alpha *= this.opacity;
        }
        return Mth.clamp(alpha, 0.0f, 1.0f);
    }

    /**
     * Samples the additive blending factor [0.0, 1.0] at normalized lifetime {@code progress}.
     */
    public float sampleAdditive(float progress) {
        return resolveChannels().sampleAdditive(progress);
    }

    /**
     * Samples the incandescent core-glow intensity {@code >= 0.0} at normalized lifetime {@code progress}.
     */
    public float sampleGlow(float progress) {
        return resolveChannels().sampleGlow(progress);
    }

    /**
     * Computes the effective uniform scale factor at normalized lifetime {@code progress}, combining
     * linear {@code startScale -> endScale} interpolation with the animated {@code scale} channel.
     */
    public float computeModelScale(float progress) {
        float clamped = Mth.clamp(progress, 0.0f, 1.0f);
        float lerped = this.startScale + (this.endScale - this.startScale) * clamped;
        return lerped * resolveChannels().sampleScale(clamped);
    }

    @Nullable
    public String getChannelsId() {
        return this.channelsId;
    }

    @Nullable
    public AnimatableChannelProfile getInlineChannels() {
        return this.inlineChannels;
    }

    public VfxTransparencyModifier getTransparencyModifier() {
        return this.transparencyModifier;
    }

    public boolean hasTransparencyModifier() {
        return this.transparencyModifier.isActive();
    }

    public boolean hasAnyEmissive() {
        return resolveChannels().hasAnyEmissive();
    }

    public float getOpacity() {
        return this.opacity;
    }

    public boolean isCull() {
        return this.cull;
    }

    public boolean isTextureSmoothing() {
        return this.textureSmoothing;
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
}
