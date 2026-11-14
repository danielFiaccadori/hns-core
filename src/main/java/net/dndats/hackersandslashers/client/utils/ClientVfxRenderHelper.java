package net.dndats.hackersandslashers.client.utils;

import net.dndats.hackersandslashers.client.effects.layers.ModRenderTypes;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.TrailSystem;
import net.dndats.hackersandslashers.scripting.script_classes.VfxRenderParameters;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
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
     * Resolves the ordered list of {@link RenderType} passes for a texture and {@link VfxRenderParameters}.
     */
    public static List<RenderType> resolveRenderTypes(ResourceLocation texture, VfxRenderParameters renderParams) {
        return ModRenderTypes.getTrailRenderTypes(texture, renderParams);
    }

    /**
     * Resolves packed light coordinates honoring the {@link VfxRenderParameters#isEmissive()} flag.
     */
    public static int resolvePackedLight(VfxRenderParameters renderParams, int worldPackedLight) {
        VfxRenderParameters safe = renderParams != null ? renderParams : VfxRenderParameters.defaults();
        return safe.isEmissive() ? LightTexture.FULL_BRIGHT : worldPackedLight;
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

