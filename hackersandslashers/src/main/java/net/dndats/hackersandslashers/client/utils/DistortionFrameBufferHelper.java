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
 * Helper utility responsible for capturing the scene color and depth buffers into dedicated secondary
 * framebuffers for screen-space refraction and distortion shaders, preventing OpenGL feedback loops.
 */
@OnlyIn(Dist.CLIENT)
public class DistortionFrameBufferHelper {

    private static TextureTarget distortionTarget = null;

    /**
     * Captures the active scene color and depth buffers into our dedicated distortion target,
     * keeping the primary target free for feedback-safe refraction, blur, and motion blur passes.
     *
     * @param mainTarget The primary Minecraft render target containing the rendered scene.
     */
    public static void captureScreen(RenderTarget mainTarget) {
        if (mainTarget == null || mainTarget.width <= 0 || mainTarget.height <= 0) {
            return;
        }

        // Query active viewport dimensions in case external shaderpacks use custom resolution scaling
        int[] viewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        int srcW = viewport[2] > 0 ? viewport[2] : mainTarget.width;
        int srcH = viewport[3] > 0 ? viewport[3] : mainTarget.height;

        if (distortionTarget == null || distortionTarget.width != srcW || distortionTarget.height != srcH) {
            if (distortionTarget != null) {
                distortionTarget.destroyBuffers();
            }
            distortionTarget = new TextureTarget(srcW, srcH, true, Minecraft.ON_OSX);
            distortionTarget.setFilterMode(GL11.GL_LINEAR);
        }

        int previousDrawFbo = GlStateManager._getInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int previousReadFbo = GlStateManager._getInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);

        int sourceFbo = (previousDrawFbo > 0 && previousDrawFbo != distortionTarget.frameBufferId)
                ? previousDrawFbo
                : mainTarget.frameBufferId;

        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, sourceFbo);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, distortionTarget.frameBufferId);

        GL30.glBlitFramebuffer(
                0, 0, srcW, srcH,
                0, 0, distortionTarget.width, distortionTarget.height,
                GL11.GL_COLOR_BUFFER_BIT,
                GL11.GL_LINEAR
        );

        GL30.glBlitFramebuffer(
                0, 0, srcW, srcH,
                0, 0, distortionTarget.width, distortionTarget.height,
                GL11.GL_DEPTH_BUFFER_BIT,
                GL11.GL_NEAREST
        );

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
        return distortionTarget != null ? distortionTarget.getColorTextureId() : 0;
    }

    /**
     * @return OpenGL texture ID of the captured scene depth buffer, or 0 if uninitialized.
     */
    public static int getCapturedDepthTextureId() {
        return distortionTarget != null ? distortionTarget.getDepthTextureId() : 0;
    }

    /**
     * Detects whether an external shaderpack (such as Iris or Oculus) is active.
     *
     * @return True if a third-party shaderpack is actively running.
     */
    public static boolean isExternalShaderPackActive() {
        return ShaderHelper.isShaderPackInUse();
    }

    /**
     * Cleans up and frees all framebuffer resources.
     */
    public static void destroy() {
        if (distortionTarget != null) {
            distortionTarget.destroyBuffers();
            distortionTarget = null;
        }
    }
}
