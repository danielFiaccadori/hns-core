package net.dndats.hackersandslashers.client.utils;

import net.dndats.hackersandslashers.client.effects.layers.ModRenderTypes;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.TrailSystem;
import net.dndats.hackersandslashers.scripting.script_classes.VfxRenderParameters;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.List;

/**
 * Stateless client-side rendering helper shared across trails, world VFX entities,
 * and player-attached Blockbench VFX models.
 */
@OnlyIn(Dist.CLIENT)
public final class ClientVfxRenderHelper {

    private ClientVfxRenderHelper() {
    }

    /**
     * Resolves the ordered list of {@link RenderType} passes for a texture, parameters, and sampled channels.
     */
    public static List<RenderType> resolveRenderTypes(ResourceLocation texture, VfxRenderParameters renderParams,
                                                      float additive, float glow) {
        return ModRenderTypes.getTrailRenderTypes(texture, renderParams, additive, glow);
    }

    /**
     * Resolves the ordered list of {@link RenderType} passes at normalized lifetime progress.
     */
    public static List<RenderType> resolveRenderTypes(ResourceLocation texture, VfxRenderParameters renderParams, float progress) {
        VfxRenderParameters safe = renderParams != null ? renderParams : VfxRenderParameters.defaults();
        return ModRenderTypes.getTrailRenderTypes(
                texture,
                safe,
                safe.sampleAdditive(progress),
                safe.sampleGlow(progress)
        );
    }

    /**
     * Resolves packed light coordinates from sampled emissive channels ({@code additive} and {@code glow}),
     * using full-bright lighting whenever either channel exceeds the emissive threshold.
     */
    public static int resolvePackedLight(float additive, float glow, int worldPackedLight) {
        return Math.max(additive, glow) > 0.1f ? LightTexture.FULL_BRIGHT : worldPackedLight;
    }

    /**
     * Resolves packed light coordinates by sampling {@link VfxRenderParameters} at normalized progress.
     */
    public static int resolvePackedLight(VfxRenderParameters renderParams, float progress, int worldPackedLight) {
        VfxRenderParameters safe = renderParams != null ? renderParams : VfxRenderParameters.defaults();
        return resolvePackedLight(safe.sampleAdditive(progress), safe.sampleGlow(progress), worldPackedLight);
    }

    /**
     * Encodes the normalized {@code additive} channel [0, 1] into vertex overlay U coordinate [0..1000].
     */
    public static int encodeOverlayU(float additive) {
        return Mth.clamp(Math.round(additive * 1000.0f), 0, 1000);
    }

    /**
     * Encodes the {@code glow} channel [0, 30] into vertex overlay V coordinate [0..30000].
     */
    public static int encodeOverlayV(float glow) {
        return Mth.clamp(Math.round(glow * 1000.0f), 0, 30000);
    }

    /**
     * Encodes both {@code additive} and {@code glow} channels into a packed overlay integer.
     */
    public static int encodeChannelOverlay(float additive, float glow) {
        return OverlayTexture.pack(encodeOverlayU(additive), encodeOverlayV(glow));
    }

    /**
     * Returns packed per-vertex channel UV1 when rendering with dynamic/distortion VFX shaders,
     * or {@link OverlayTexture#NO_OVERLAY} when falling back to vanilla/external shader packs.
     */
    public static int resolvePackedOverlay(RenderType renderType, float additive, float glow) {
        return ModRenderTypes.usesVfxChannelUv1(renderType)
                ? encodeChannelOverlay(additive, glow)
                : OverlayTexture.NO_OVERLAY;
    }

    /**
     * Samples the effective RGB integer color at normalized lifetime progress [0, 1] and gradient coordinate.
     */
    public static int sampleColorRgb(VfxRenderParameters renderParams, float progress, float gradientCoord, int fallbackRgb) {
        VfxRenderParameters safe = renderParams != null ? renderParams : VfxRenderParameters.defaults();
        return TrailSystem.sampleAnimatedColor(
                safe.getEffectiveColor(),
                Mth.clamp(progress, 0.0f, 1.0f),
                Mth.clamp(gradientCoord, 0.0f, 1.0f),
                fallbackRgb
        );
    }

    /**
     * Evaluates RGBA 0..255 components into an ARGB packed integer ready for {@code VertexConsumer#setColor(int)}.
     */
    public static int packArgb(int rgb, float alpha) {
        int clampedAlpha = Mth.clamp((int) (alpha * 255.0f), 0, 255);
        return (clampedAlpha << 24) | (rgb & 0x00FFFFFF);
    }
}
