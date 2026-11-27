package net.dndats.hackersandslashers.client.utils;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.client.effects.layers.ModRenderTypes;
import net.minecraft.Util;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Helper utility managing ground slam filled heat blast distortion fields.
 * Uses a dedicated shockwave distortion Core Shader, filling the entire interior of the shockwave,
 * slightly extending past the particle ring, and lingering as residual heat haze on the ground.
 */
@OnlyIn(Dist.CLIENT)
public class ShockwaveDistortionHelper {

    public record ShockwaveDistortion(
            Vector3f pos,
            float maxRadius,
            float intensity,
            long startTime,
            long lifetimeMs
    ) {}

    private static final List<ShockwaveDistortion> DISTORTIONS = new ArrayList<>();
    private static final ResourceLocation SHOCKWAVE_TEXTURE = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/vfx/shockwave_pop_distortion.png");

    private static final int SEGMENTS = 24;

    /**
     * Spawns a new planar filled shockwave distortion effect.
     *
     * @param x World X coordinate of impact.
     * @param y World Y surface coordinate of impact.
     * @param z World Z coordinate of impact.
     * @param shockwaveRadius Base radius of the shockwave particle ring.
     */
    public static void spawn(double x, double y, double z, float shockwaveRadius) {
        // Prevent duplicate shockwaves spawned on the exact same spot within 150ms
        long now = Util.getMillis();
        for (ShockwaveDistortion existing : DISTORTIONS) {
            if (existing.pos.distanceSquared((float) x, (float) y, (float) z) < 1.0f && (now - existing.startTime) < 150L) {
                return;
            }
        }

        // Estimate drop height from radius: radius = 1.8f + dropHeight * 0.55f
        float estimatedHeight = Math.max(0.0f, (shockwaveRadius - 1.8f) / 0.55f);
        float normalizedHeight = Math.clamp(estimatedHeight / 8.0f, 0.0f, 1.0f);

        // Smooth curve: subtle on small hops (~0.08), scaling up to 1.0 on high drops
        float curved = (float) Math.pow(normalizedHeight, 1.2);
        float intensity = 0.08f + curved * 0.92f;

        // Blast field extends slightly past the shockwave ring (~15% larger)
        float maxBlastRadius = shockwaveRadius * 1.15f;

        // Lifetime lingers as thermal heat haze (400ms on small hops up to 800ms on high drops)
        long lifetime = (long) (400L + (curved * 400L));

        DISTORTIONS.add(new ShockwaveDistortion(
                new Vector3f((float) x, (float) y, (float) z),
                maxBlastRadius,
                intensity,
                now,
                lifetime
        ));
    }

    /**
     * @return True if any shockwave distortion is currently active and requires screen framebuffer capture.
     */
    public static boolean hasActiveDistortion() {
        return !DISTORTIONS.isEmpty();
    }

    /**
     * Clears all active shockwave distortion instances.
     */
    public static void clear() {
        DISTORTIONS.clear();
    }

    /**
     * Renders all active ground shockwave filled distortion fields.
     */
    public static void render(
            PoseStack poseStack,
            MultiBufferSource.BufferSource bufferSource,
            Vec3 cameraPos,
            long now,
            boolean shadersActive,
            Set<RenderType> usedRenderTypes
    ) {
        if (DISTORTIONS.isEmpty()) return;

        DISTORTIONS.removeIf(d -> (now - d.startTime) >= d.lifetimeMs);
        if (DISTORTIONS.isEmpty()) return;

        for (ShockwaveDistortion d : DISTORTIONS) {
            float progress = Math.clamp((now - d.startTime) / (float) d.lifetimeMs, 0.0f, 1.0f);

            // Phase 1: Rapid outward blast expansion during first 35% of lifetime
            float expandProgress = Math.clamp(progress / 0.35f, 0.0f, 1.0f);
            float easedExpansion = (float) (1.0 - Math.pow(1.0 - expandProgress, 3));
            float currentRadius = 0.5f + (d.maxRadius - 0.5f) * easedExpansion;

            // Phase 2: Lingering heat haze dissipation
            float fade = 1.0f - progress;
            float vertexFade = fade * fade;

            if (vertexFade < 0.005f) continue;

            renderFilledBlastField(
                    poseStack, bufferSource, cameraPos, d.pos,
                    currentRadius, d.intensity, vertexFade, progress, shadersActive, usedRenderTypes
            );
        }
    }

    private static void renderFilledBlastField(
            PoseStack poseStack,
            MultiBufferSource.BufferSource bufferSource,
            Vec3 cameraPos,
            Vector3f center,
            float currentRadius,
            float intensity,
            float vertexFade,
            float progress,
            boolean shadersActive,
            Set<RenderType> usedRenderTypes
    ) {
        VertexConsumer consumer;
        if (shadersActive) {
            consumer = DistortionDirectMeshHelper.createShockwaveRecordingConsumer(SHOCKWAVE_TEXTURE, intensity);
        } else {
            RenderType renderType = ModRenderTypes.getShockwaveDistortionRenderType(SHOCKWAVE_TEXTURE, intensity);
            usedRenderTypes.add(renderType);
            consumer = ClientVfxRenderHelper.getBufferedVfxConsumer(bufferSource, renderType);
        }

        float px = center.x() - (float) cameraPos.x();
        float py = center.y() - (float) cameraPos.y() + 0.05f;
        float pz = center.z() - (float) cameraPos.z();

        // Subtle rotation drift simulating thermal convection
        float uvRot = progress * 0.15f;

        for (int i = 0; i < SEGMENTS; i++) {
            float a1 = (float) (i * 2 * Math.PI / SEGMENTS);
            float a2 = (float) ((i + 1) * 2 * Math.PI / SEGMENTS);

            float cos1 = Mth.cos(a1);
            float sin1 = Mth.sin(a1);
            float cos2 = Mth.cos(a2);
            float sin2 = Mth.sin(a2);

            float uRotCos1 = Mth.cos(a1 + uvRot);
            float uRotSin1 = Mth.sin(a1 + uvRot);
            float uRotCos2 = Mth.cos(a2 + uvRot);
            float uRotSin2 = Mth.sin(a2 + uvRot);

            float x1 = cos1 * currentRadius;
            float z1 = sin1 * currentRadius;
            float x2 = cos2 * currentRadius;
            float z2 = sin2 * currentRadius;

            // Map UV coordinates (0.0 to 1.0) with (0.5, 0.5) at the center
            float u1 = 0.5f + (uRotCos1 * 0.5f);
            float v1 = 0.5f + (uRotSin1 * 0.5f);
            float u2 = 0.5f + (uRotCos2 * 0.5f);
            float v2 = 0.5f + (uRotSin2 * 0.5f);

            consumer.addVertex(poseStack.last().pose(), px, py, pz)
                    .setColor(1.0f, 1.0f, 1.0f, vertexFade).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(poseStack.last(), 0.0f, 1.0f, 0.0f);
            consumer.addVertex(poseStack.last().pose(), px + x1, py, pz + z1)
                    .setColor(1.0f, 1.0f, 1.0f, vertexFade).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(poseStack.last(), 0.0f, 1.0f, 0.0f);
            consumer.addVertex(poseStack.last().pose(), px + x2, py, pz + z2)
                    .setColor(1.0f, 1.0f, 1.0f, vertexFade).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(poseStack.last(), 0.0f, 1.0f, 0.0f);
            consumer.addVertex(poseStack.last().pose(), px, py, pz)
                    .setColor(1.0f, 1.0f, 1.0f, vertexFade).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(poseStack.last(), 0.0f, 1.0f, 0.0f);
        }
    }
}
