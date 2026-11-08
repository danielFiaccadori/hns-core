package net.dndats.hackersandslashers.client.utils;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * This class is responsible to add the HnS distortion effects
 * 
 * Helper utility responsible for capturing the scene color buffer into a dedicated secondary
 * framebuffer for screen-space refraction and distortion shaders, preventing OpenGL feedback loops.
 */
@OnlyIn(Dist.CLIENT)
public class DistortionFrameBufferHelper {

    private static TextureTarget distortionTarget = null;
    private static Boolean cachedShaderPackActive = null;
    private static long lastShaderPackCheckTime = 0L;

    /**
     * Captures the current color buffer into the distortion buffer.
     * When external shaderpacks (Iris/Oculus) are active, intelligently reads from the active draw
     * framebuffer and respects shaderpack resolution scaling.
     *
     * @param mainTarget The primary Minecraft render target containing the rendered scene.
     */
    public static void captureScreen(RenderTarget mainTarget) {
        if (mainTarget == null || mainTarget.width <= 0 || mainTarget.height <= 0) {
            return;
        }

        // Query active viewport dimensions in case external shaderpack uses custom resolution scaling
        int[] viewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        int srcW = viewport[2] > 0 ? viewport[2] : mainTarget.width;
        int srcH = viewport[3] > 0 ? viewport[3] : mainTarget.height;

        // Reallocate or resize the target if resolution changed or if uninitialized
        if (distortionTarget == null || distortionTarget.width != srcW || distortionTarget.height != srcH) {
            if (distortionTarget != null) {
                distortionTarget.destroyBuffers();
            }
            distortionTarget = new TextureTarget(srcW, srcH, true, Minecraft.ON_OSX);
            distortionTarget.setFilterMode(GL11.GL_LINEAR);
        }

        int previousDrawFbo = GlStateManager._getInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int previousReadFbo = GlStateManager._getInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);

        // Determine source FBO: if a non-zero FBO is currently active and not our own target, capture from it
        int sourceFbo = (previousDrawFbo > 0 && previousDrawFbo != distortionTarget.frameBufferId)
                ? previousDrawFbo
                : mainTarget.frameBufferId;

        // Blit color buffer from source to distortionTarget via direct VRAM blit
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, sourceFbo);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, distortionTarget.frameBufferId);

        // 1. Color buffer with linear interpolation
        GL30.glBlitFramebuffer(
                0, 0, srcW, srcH,
                0, 0, distortionTarget.width, distortionTarget.height,
                GL11.GL_COLOR_BUFFER_BIT,
                GL11.GL_LINEAR
        );

        // 2. Depth buffer with nearest sampling (required by OpenGL spec) for depth-aware weapon guarding
        GL30.glBlitFramebuffer(
                0, 0, srcW, srcH,
                0, 0, distortionTarget.width, distortionTarget.height,
                GL11.GL_DEPTH_BUFFER_BIT,
                GL11.GL_NEAREST
        );

        // Restore prior framebuffer bindings and viewport
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousReadFbo);
        if (previousDrawFbo > 0 && previousDrawFbo != mainTarget.frameBufferId) {
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDrawFbo);
            if (viewport[2] > 0 && viewport[3] > 0) {
                RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
            }
        } else {
            mainTarget.bindWrite(true);
        }
    }

    /**
     * @return OpenGL texture ID of the captured scene, or 0 if uninitialized.
     */
    public static int getCapturedTextureId() {
        if (distortionTarget != null) {
            return distortionTarget.getColorTextureId();
        }
        return 0;
    }

    /**
     * @return OpenGL texture ID of the captured scene depth buffer, or 0 if uninitialized.
     */
    public static int getCapturedDepthTextureId() {
        if (distortionTarget != null) {
            return distortionTarget.getDepthTextureId();
        }
        return 0;
    }

    /**
     * Detects whether an external shaderpack (such as Iris or Oculus) is active using reflection.
     * When external shaders are in use, core screen-space sampling can conflict with composite pipelines.
     *
     * @return True if a third-party shaderpack is actively running.
     */
    public static boolean isExternalShaderPackActive() {
        long now = System.currentTimeMillis();
        if (cachedShaderPackActive != null && (now - lastShaderPackCheckTime) < 1000L) {
            return cachedShaderPackActive;
        }
        lastShaderPackCheckTime = now;
        try {
            Class<?> irisApiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object apiInstance = irisApiClass.getMethod("getInstance").invoke(null);
            cachedShaderPackActive = (Boolean) irisApiClass.getMethod("isShaderPackInUse").invoke(apiInstance);
        } catch (Throwable ignored) {
            cachedShaderPackActive = false;
        }
        return cachedShaderPackActive != null && cachedShaderPackActive;
    }

    /**
     * Cleans up and frees framebuffer resources.
     */
    public static void destroy() {
        if (distortionTarget != null) {
            distortionTarget.destroyBuffers();
            distortionTarget = null;
        }
    }
}
