package net.dndats.hackersandslashers.utils.helper;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.config.StealthoMeterStyle;
import net.dndats.hackersandslashers.debug.DebugManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

@OnlyIn(Dist.CLIENT)
public class OverlayHelper {

    /**
     * Renders an overlay texture with specific blending and shader settings.
     *
     * @param event      The GUI render event.
     * @param filepath   The texture file path.
     * @param player     The player instance.
     * @param posX       X position on screen.
     * @param posY       Y position on screen.
     * @param textureSize The size of the texture.
     * @param alpha      Transparency (0.0f - 1.0f).
     * @param blendFunc  A functional interface for setting the blending function.
     */

    private static void renderOverlay(RenderGuiEvent.Pre event, String filepath, Player player, int posX, int posY, int textureSize, float alpha, float[] color, Runnable blendFunc) {
        if (player == null) return;

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);

        blendFunc.run();

        RenderSystem.setShaderColor(color[0], color[1], color[2], alpha);

        event.getGuiGraphics().blit(
                ResourceLocation.parse(filepath),
                posX, posY, 0, 0,
                textureSize, textureSize,
                textureSize, textureSize
        );

        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }


    /**
     * Renders the Stealth'o Meter overlay on screen
     */

    public static void renderStealthOMeterOverlay(RenderGuiEvent.Pre event, String filepath, Player player) {
        Window window = Minecraft.getInstance().getWindow();
        double scale = window.getGuiScale();
        int width = (int) (window.getScreenWidth() / scale);
        int height = (int) (window.getScreenHeight() / scale);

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

        float[] color;

        if (DebugManager.isPlayerTargetForMobType(player, EntityType.ENDERMAN)) {
            color = new float[]{0.8f, 0.2f, 1.0f};

            float shakeIntensity = 4.0f;
            RandomSource random = player.level().random;
            posX += (int)((random.nextFloat() - 0.5f) * shakeIntensity);
            posY += (int)((random.nextFloat() - 0.5f) * shakeIntensity);
        } else {
            color = player.hasEffect(ModMobEffects.STAGGER) ? new float[]{1.0f, 0.0f, 0.0f} : new float[]{1.0f, 1.0f, 1.0f};
        }

        renderOverlay(event, filepath, player, posX, posY, textureSize, 0.75f, color, () ->
                RenderSystem.blendFuncSeparate(
                        GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR,
                        GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR,
                        GlStateManager.SourceFactor.ONE,
                        GlStateManager.DestFactor.ZERO
                )
        );
    }

    public static void renderEnergyOverlay(RenderGuiEvent.Pre event, String filepath, Player player) {
        Window window = Minecraft.getInstance().getWindow();
        double scale = window.getGuiScale();
        int width = (int) (window.getScreenWidth() / scale);
        int height = (int) (window.getScreenHeight() / scale);

        int textureWidth = 82;
        int textureHeight = 32;

        int xOffset = -2;
        int yOffset = -11;

        int posX = (width / 2) + 10 + xOffset;

        int posY = height - 39 - textureHeight + 20 + yOffset;

        boolean hasBubbles = player.isEyeInFluid(net.minecraft.tags.FluidTags.WATER) || player.getAirSupply() < player.getMaxAirSupply();
        if (hasBubbles) {
            posY -= 10;
        }

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        event.getGuiGraphics().blit(
                ResourceLocation.parse(filepath),
                posX, posY,
                0, 0,
                textureWidth, textureHeight,
                textureWidth, textureHeight
        );

        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    /**
     * Renders the Upper parry cooldown layer overlay on screen.
     */

    public static void renderUpperCooldownOverlay(RenderGuiEvent.Pre event, String filepath, Player player) {
        Window window = Minecraft.getInstance().getWindow();
        double scale = window.getGuiScale();
        int width = (int) (window.getScreenWidth() / scale);
        int height = (int) (window.getScreenHeight() / scale);

        int textureSize = 8;
        int halfTexture = textureSize / 2;
        int posX = (width / 2) - halfTexture;
        int posY = ((height / 2) - textureSize) - 11;

        float[] color = player.hasEffect(ModMobEffects.STAGGER) ? new float[]{1.0f, 0.0f, 0.0f} : new float[]{1.0f, 1.0f, 1.0f};

        renderOverlay(event, filepath, player, posX, posY, textureSize, 0.25f, color, () ->
                RenderSystem.blendFuncSeparate(
                        GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR,
                        GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR,
                        GlStateManager.SourceFactor.ONE,
                        GlStateManager.DestFactor.ZERO
                )
        );
    }

    /**
     * Renders the base parry cooldown layer overlay on screen.
     */
    public static void renderBaseCooldownOverlay(RenderGuiEvent.Pre event, String filepath, Player player) {
        Window window = Minecraft.getInstance().getWindow();
        double scale = window.getGuiScale();
        int width = (int) (window.getScreenWidth() / scale);
        int height = (int) (window.getScreenHeight() / scale);

        int textureSize = 8;
        int halfTexture = textureSize / 2;
        int posX = (width / 2) - halfTexture;
        int posY = ((height / 2) - textureSize) - 11;

        float[] color = player.hasEffect(ModMobEffects.STAGGER) ? new float[]{1.0f, 0.0f, 0.0f} : new float[]{1.0f, 1.0f, 1.0f};

        renderOverlay(event, filepath, player, posX, posY, textureSize, 0.25f, color, () ->
                RenderSystem.blendFunc(
                        GlStateManager.SourceFactor.SRC_ALPHA,
                        GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA
                )
        );
    }
}
