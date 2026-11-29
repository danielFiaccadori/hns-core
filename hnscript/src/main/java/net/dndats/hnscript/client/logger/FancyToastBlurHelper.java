package net.dndats.hnscript.client.logger;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Helper responsible for capturing the active framebuffer once per frame and rendering
 * a frosted-glass backdrop blur behind FancyLogger 9-slice toast cards.
 */
@OnlyIn(Dist.CLIENT)
public final class FancyToastBlurHelper {

    private static ShaderInstance backdropBlurShader;
    private static TextureTarget blurCaptureTarget;

    private FancyToastBlurHelper() {
    }

    /**
     * Stores the registered backdrop blur core shader.
     */
    public static void setBackdropBlurShader(@Nullable ShaderInstance shader) {
        backdropBlurShader = shader;
    }

    /**
     * Captures the currently rendered color framebuffer into a dedicated secondary target
     * so toast cards can sample a blurred backdrop without OpenGL feedback loops.
     */
    public static void captureBackdrop(GuiGraphics guiGraphics) {
        if (backdropBlurShader == null || guiGraphics == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        RenderTarget mainTarget = mc.getMainRenderTarget();
        if (mainTarget == null || mainTarget.width <= 0 || mainTarget.height <= 0) {
            return;
        }

        // Flush any buffered HUD/screen draws before capturing the framebuffer snapshot
        guiGraphics.flush();

        int[] viewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        int srcW = viewport[2] > 0 ? viewport[2] : mainTarget.width;
        int srcH = viewport[3] > 0 ? viewport[3] : mainTarget.height;

        if (blurCaptureTarget == null || blurCaptureTarget.width != srcW || blurCaptureTarget.height != srcH) {
            if (blurCaptureTarget != null) {
                blurCaptureTarget.destroyBuffers();
            }
            blurCaptureTarget = new TextureTarget(srcW, srcH, false, Minecraft.ON_OSX);
            blurCaptureTarget.setFilterMode(GL11.GL_LINEAR);
        }

        int previousDrawFbo = GlStateManager._getInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int previousReadFbo = GlStateManager._getInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);

        int sourceFbo = (previousDrawFbo > 0 && previousDrawFbo != blurCaptureTarget.frameBufferId)
                ? previousDrawFbo
                : mainTarget.frameBufferId;

        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, sourceFbo);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, blurCaptureTarget.frameBufferId);

        GL30.glBlitFramebuffer(
                0, 0, srcW, srcH,
                0, 0, blurCaptureTarget.width, blurCaptureTarget.height,
                GL11.GL_COLOR_BUFFER_BIT,
                GL11.GL_LINEAR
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
     * Renders a frosted blurred backdrop rectangle using the active {@link GuiGraphics} pose transform.
     */
    public static void drawBlurredBackdrop(
            GuiGraphics guiGraphics,
            int x,
            int y,
            int width,
            int height,
            float blurRadiusGuiPx,
            float alpha
    ) {
        if (backdropBlurShader == null || blurCaptureTarget == null || alpha <= 0.02f || width <= 0 || height <= 0) {
            return;
        }
        int capturedTexId = blurCaptureTarget.getColorTextureId();
        if (capturedTexId <= 0) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        float guiScale = (float) mc.getWindow().getGuiScale();
        float screenBlurRadius = Math.max(0.0f, blurRadiusGuiPx * Math.max(1.0f, guiScale) * Mth.clamp(alpha, 0.0f, 1.0f));

        guiGraphics.flush();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        Uniform uScreenSize = backdropBlurShader.getUniform("ScreenSize");
        if (uScreenSize != null) {
            uScreenSize.set((float) blurCaptureTarget.width, (float) blurCaptureTarget.height);
        }
        Uniform uBlurRadius = backdropBlurShader.getUniform("BlurRadius");
        if (uBlurRadius != null) {
            uBlurRadius.set(screenBlurRadius);
        }

        Matrix4f poseMatrix = guiGraphics.pose().last().pose();
        float clampedAlpha = Mth.clamp(alpha, 0.0f, 1.0f);

        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        buffer.addVertex(poseMatrix, (float) x, (float) y, 0.0f).setColor(1.0f, 1.0f, 1.0f, clampedAlpha);
        buffer.addVertex(poseMatrix, (float) x, (float) (y + height), 0.0f).setColor(1.0f, 1.0f, 1.0f, clampedAlpha);
        buffer.addVertex(poseMatrix, (float) (x + width), (float) (y + height), 0.0f).setColor(1.0f, 1.0f, 1.0f, clampedAlpha);
        buffer.addVertex(poseMatrix, (float) (x + width), (float) y, 0.0f).setColor(1.0f, 1.0f, 1.0f, clampedAlpha);

        MeshData mesh = buffer.build();
        if (mesh != null) {
            RenderSystem.setShader(() -> backdropBlurShader);
            RenderSystem.setShaderTexture(0, capturedTexId);
            BufferUploader.drawWithShader(mesh);
        }

        RenderSystem.setShaderTexture(0, 0);
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    /**
     * Releases any allocated backdrop capture framebuffer resources.
     */
    public static void destroy() {
        if (blurCaptureTarget != null) {
            blurCaptureTarget.destroyBuffers();
            blurCaptureTarget = null;
        }
    }
}
