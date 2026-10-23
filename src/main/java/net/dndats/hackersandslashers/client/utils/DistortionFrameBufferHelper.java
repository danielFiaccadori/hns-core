package net.dndats.hackersandslashers.client.utils;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Helper utility responsible for capturing the scene color buffer into a dedicated secondary
 * framebuffer for screen-space refraction and distortion shaders, preventing OpenGL feedback loops.
 */
@OnlyIn(Dist.CLIENT)
public class DistortionFrameBufferHelper {

    private static TextureTarget distortionTarget = null;
    private static Boolean cachedShaderPackActive = null;
    private static long lastShaderPackCheckTime = 0L;

    /**
     * Captures the current color buffer of the provided main render target into the distortion buffer.
     *
     * @param mainTarget The primary Minecraft render target containing the rendered scene.
     */
    public static void captureScreen(RenderTarget mainTarget) {
        if (mainTarget == null || mainTarget.width <= 0 || mainTarget.height <= 0) {
            return;
        }

        // Reallocate or resize the target if resolution changed or if uninitialized
        if (distortionTarget == null || distortionTarget.width != mainTarget.width || distortionTarget.height != mainTarget.height) {
            if (distortionTarget != null) {
                distortionTarget.destroyBuffers();
            }
            distortionTarget = new TextureTarget(mainTarget.width, mainTarget.height, false, Minecraft.ON_OSX);
            distortionTarget.setFilterMode(GL11.GL_LINEAR);
        }

        // Blit color buffer from mainTarget to distortionTarget via direct VRAM blit
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, mainTarget.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, distortionTarget.frameBufferId);

        GL30.glBlitFramebuffer(
                0, 0, mainTarget.width, mainTarget.height,
                0, 0, distortionTarget.width, distortionTarget.height,
                GL11.GL_COLOR_BUFFER_BIT,
                GL11.GL_LINEAR
        );

        // Restore main target as active draw framebuffer and reset viewport
        mainTarget.bindWrite(true);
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
