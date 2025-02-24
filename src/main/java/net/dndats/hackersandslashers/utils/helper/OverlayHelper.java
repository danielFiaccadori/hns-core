package net.dndats.hackersandslashers.utils.helper;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.config.StealthoMeterStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

@OnlyIn(Dist.CLIENT)
public class OverlayHelper {

    /**
     * Renders an overlay texture on the screen with a "negative color" effect,
     * similar to the crosshair effect in Minecraft.
     *
     * @param event   The GUI render event.
     * @param filepath The filepath of the texture to render.
     * @param player   The player instance (used for context, if needed).
     */
    public static void renderStealthOMeterOverlay(RenderGuiEvent.Pre event, String filepath, Player player) {

        Window window = Minecraft.getInstance().getWindow();
        double scale = window.getGuiScale();
        int width = (int) (window.getScreenWidth() / scale);
        int height = (int) (window.getScreenHeight() / scale);

        if (player != null) {

            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            RenderSystem.setShader(GameRenderer::getPositionTexShader);

            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR,
                    GlStateManager.SourceFactor.ONE,
                    GlStateManager.DestFactor.ZERO);

            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 0.75f); // Full brightness, 50% transparency.

            int textureSize = 15;
            int halfTexture = textureSize / 2;

            int posX;
            int posY;

            if (HackersAndSlashersClient.config.stealtho_meter_style == StealthoMeterStyle.CROSSHAIR) {
                posX = (width / 2) - halfTexture - 1;
                posY = (height / 2) - textureSize + 7;
            } else {
                posX = (width / 2) - halfTexture;
                posY = ((height / 2) - textureSize) - 30;
            }

            event.getGuiGraphics().blit(
                    ResourceLocation.parse(filepath), // The texture to render.
                    posX, // X position on the screen.
                    posY, // Y position on the screen.
                    0, 0, // Texture coordinates (start at top-left of the texture).
                    textureSize, textureSize, // Width and height of the texture.
                    textureSize, textureSize // Texture atlas size (for scaling).
            );

            RenderSystem.depthMask(true);
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
            RenderSystem.setShaderColor(1, 1, 1, 1); // Reset shader color.
        }
    }

    public static void renderUpperCooldownOverlay(RenderGuiEvent.Pre event, String filepath, Player player) {

        Window window = Minecraft.getInstance().getWindow();
        double scale = window.getGuiScale();
        int width = (int) (window.getScreenWidth() / scale);
        int height = (int) (window.getScreenHeight() / scale);

        if (player != null) {

            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            RenderSystem.setShader(GameRenderer::getPositionTexShader);

            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR,
                    GlStateManager.SourceFactor.ONE,
                    GlStateManager.DestFactor.ZERO);

            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 0.5f); // Full brightness, 50% transparency.

            int textureSize = 15;
            int halfTexture = textureSize / 2;

            int posX;
            int posY;

            posX = (width / 2) - halfTexture;
            posY = ((height / 2) - textureSize) - 30;

            event.getGuiGraphics().blit(
                    ResourceLocation.parse(filepath), // The texture to render.
                    posX, // X position on the screen.
                    posY, // Y position on the screen.
                    0, 0, // Texture coordinates (start at top-left of the texture).
                    textureSize, textureSize, // Width and height of the texture.
                    textureSize, textureSize // Texture atlas size (for scaling).
            );

            RenderSystem.depthMask(true);
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
            RenderSystem.setShaderColor(1, 1, 1, 1); // Reset shader color.
        }
    }

    public static void renderBaseCooldownOverlay(RenderGuiEvent.Pre event, String filepath, Player player) {

        Window window = Minecraft.getInstance().getWindow();
        double scale = window.getGuiScale();
        int width = (int) (window.getScreenWidth() / scale);
        int height = (int) (window.getScreenHeight() / scale);

        if (player != null) {

            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            RenderSystem.setShader(GameRenderer::getPositionTexShader);

            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);

            RenderSystem.setShaderColor(0.8f, 0.8f, 0.8f, 0.25f); // Full brightness, 50% transparency.

            int textureSize = 15;
            int halfTexture = textureSize / 2;

            int posX;
            int posY;

            posX = (width / 2) - halfTexture;
            posY = ((height / 2) - textureSize) - 30;

            event.getGuiGraphics().blit(
                    ResourceLocation.parse(filepath), // The texture to render.
                    posX, // X position on the screen.
                    posY, // Y position on the screen.
                    0, 0, // Texture coordinates (start at top-left of the texture).
                    textureSize, textureSize, // Width and height of the texture.
                    textureSize, textureSize // Texture atlas size (for scaling).
            );

            RenderSystem.depthMask(true);
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
            RenderSystem.setShaderColor(1, 1, 1, 1); // Reset shader color.
        }
    }

}
