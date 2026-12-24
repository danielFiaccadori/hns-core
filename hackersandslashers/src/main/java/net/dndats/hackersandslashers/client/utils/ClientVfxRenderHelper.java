package net.dndats.hackersandslashers.client.utils;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.client.effects.layers.ModRenderTypes;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.TrailSystem;
import net.dndats.hackersandslashers.mixin.accessor.BufferSourceAccessor;
import net.dndats.hackersandslashers.scripting.script_classes.VfxRenderParameters;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.SequencedMap;
import java.util.Set;

@OnlyIn(Dist.CLIENT)
public final class ClientVfxRenderHelper {

    private static final int DEFAULT_FIXED_VFX_BUFFER_BYTES = 64 * 1024;

    private ClientVfxRenderHelper() {
    }

    public static VertexConsumer getBufferedVfxConsumer(MultiBufferSource.BufferSource bufferSource, RenderType renderType) {
        ensureFixedBuffer(bufferSource, renderType, DEFAULT_FIXED_VFX_BUFFER_BYTES);
        return bufferSource.getBuffer(renderType);
    }

    public static void ensureFixedBuffer(MultiBufferSource bufferSource, RenderType renderType, int minCapacityBytes) {
        if (bufferSource instanceof MultiBufferSource.BufferSource bs && renderType != null) {
            try {
                SequencedMap<RenderType, ByteBufferBuilder> fixed = ((BufferSourceAccessor) bs).getFixedBuffers();
                if (fixed != null && !fixed.containsKey(renderType)) {
                    SequencedMap<RenderType, ByteBufferBuilder> copy = new LinkedHashMap<>(fixed);
                    copy.put(renderType, new ByteBufferBuilder(Math.max(renderType.bufferSize(), minCapacityBytes)));
                    ((BufferSourceAccessor) bs).setFixedBuffers(copy);
                }
            } catch (Exception ignored) {
            }
        }
    }

    public static void flushOrderedVfxBatches(MultiBufferSource.BufferSource bufferSource, Set<RenderType> usedRenderTypes) {
        if (usedRenderTypes == null || usedRenderTypes.isEmpty()) {
            return;
        }
        for (RenderType rt : usedRenderTypes) {
            if (ModRenderTypes.isDistortionRenderType(rt)) {
                bufferSource.endBatch(rt);
            }
        }
        for (RenderType rt : usedRenderTypes) {
            if (!ModRenderTypes.isDistortionRenderType(rt)) {
                bufferSource.endBatch(rt);
            }
        }
    }

    public static List<RenderType> resolveRenderTypes(ResourceLocation texture, VfxRenderParameters renderParams,
                                                      float additive, float glow) {
        return ModRenderTypes.getTrailRenderTypes(texture, renderParams, additive, glow);
    }

    public static List<RenderType> resolveRenderTypes(ResourceLocation texture, VfxRenderParameters renderParams, float progress) {
        VfxRenderParameters safe = renderParams != null ? renderParams : VfxRenderParameters.defaults();
        return ModRenderTypes.getTrailRenderTypes(
                texture,
                safe,
                safe.sampleAdditive(progress),
                safe.sampleGlow(progress)
        );
    }

    public static int resolvePackedLight(float additive, float glow, int worldPackedLight) {
        return Math.max(additive, glow) > 0.1f ? LightTexture.FULL_BRIGHT : worldPackedLight;
    }

    public static int resolvePackedLight(VfxRenderParameters renderParams, float progress, int worldPackedLight) {
        VfxRenderParameters safe = renderParams != null ? renderParams : VfxRenderParameters.defaults();
        return resolvePackedLight(safe.sampleAdditive(progress), safe.sampleGlow(progress), worldPackedLight);
    }

    public static int encodeOverlayU(float additive) {
        return Mth.clamp(Math.round(additive * 1000.0f), 0, 1000);
    }

    public static int encodeOverlayV(float glow) {
        return Mth.clamp(Math.round(glow * 1000.0f), 0, 30000);
    }

    public static int encodeChannelOverlay(float additive, float glow) {
        return OverlayTexture.pack(encodeOverlayU(additive), encodeOverlayV(glow));
    }

    public static int resolvePackedOverlay(RenderType renderType, float additive, float glow) {
        return ModRenderTypes.usesVfxChannelUv1(renderType)
                ? encodeChannelOverlay(additive, glow)
                : OverlayTexture.NO_OVERLAY;
    }

    public static int sampleColorRgb(VfxRenderParameters renderParams, float progress, float gradientCoord, int fallbackRgb) {
        VfxRenderParameters safe = renderParams != null ? renderParams : VfxRenderParameters.defaults();
        return TrailSystem.sampleAnimatedColor(
                safe.getEffectiveColor(),
                Mth.clamp(progress, 0.0f, 1.0f),
                Mth.clamp(gradientCoord, 0.0f, 1.0f),
                fallbackRgb
        );
    }

    public static int packArgb(int rgb, float alpha) {
        int clampedAlpha = Mth.clamp((int) (alpha * 255.0f), 0, 255);
        return (clampedAlpha << 24) | (rgb & 0x00FFFFFF);
    }
}
