package net.dndats.hackersandslashers.utils.helper;
import net.dndats.hackersandslashers.config.ClientConfig;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.config.StealthoMeterStyle;
import net.dndats.hackersandslashers.debug.DebugManager;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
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

        if (ClientConfig.STEALTHO_METER_STYLE.get() == StealthoMeterStyle.CROSSHAIR) {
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

    public static void renderEnergyOverlay(RenderGuiEvent.Pre event, String barTexturePath, Player player, float alpha, boolean isStaggered) {
        Window window = Minecraft.getInstance().getWindow();
        double scale = window.getGuiScale();
        int width = (int) (window.getScreenWidth() / scale);
        int height = (int) (window.getScreenHeight() / scale);

        int textureWidth = 80;
        int textureHeight = 9;
        int xOffset = 0;
        int yOffset = -22;

        int posX = (width / 2) + 10 + xOffset;
        int posY = height - 39 - textureHeight + 20 + yOffset;

        boolean hasBubbles = player.isEyeInFluid(net.minecraft.tags.FluidTags.WATER) || player.getAirSupply() < player.getMaxAirSupply();
        if (hasBubbles) {
            posY -= 10;
        }

        int shakeX = 0;
        int shakeY = 0;

        if (isStaggered) {
            long now = System.currentTimeMillis();
            long timeSinceStart = now - EnergyManager.getStaggerStartTime();
            long shakeDuration = 1000;

            if (timeSinceStart < shakeDuration) {
                long seed = now / 50;
                java.util.Random random = new java.util.Random(seed);
                int intensity = 2;

                shakeX = random.nextInt((intensity * 2) + 1) - intensity;
                shakeY = random.nextInt((intensity * 2) + 1) - intensity;
            }
        }

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);

        boolean hasHunger = player.hasEffect(MobEffects.HUNGER);
        boolean hasSaturation = player.getFoodData().getSaturationLevel() > 0;

        if (isStaggered) {
            RenderSystem.setShaderColor(1.0f, 0.2f, 0.2f, alpha);
        } else if (hasHunger) {
            RenderSystem.setShaderColor(0.6f, 0.8f, 0.6f, alpha);
        } else {
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, alpha);
        }

        event.getGuiGraphics().blit(
                ResourceLocation.parse(barTexturePath),
                posX + shakeX, posY + shakeY,
                0, 0,
                textureWidth, textureHeight,
                textureWidth, textureHeight
        );

        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, alpha);

        if (hasSaturation && !isStaggered) {
            renderGlintEffect(event, posX, posY, textureWidth, textureHeight, alpha);
        }

        if (isStaggered) {
            event.getGuiGraphics().blit(
                    ResourceLocation.parse("hackersandslashers:textures/screens/energy/energy_shattered.png"),
                    posX + shakeX, posY + shakeY,
                    0, 0,
                    textureWidth, textureHeight,
                    textureWidth, textureHeight
            );
        }

        long now = System.currentTimeMillis();
        long timeSinceBlinkStart = now - EnergyManager.getBlinkStartTime();
        long blinkDuration = 200;

        if (timeSinceBlinkStart < blinkDuration) {

//            float blinkAlpha = (float) (Math.abs(Math.sin((double) timeSinceBlinkStart / blinkDuration * Math.PI)) * 0.7f + 0.3f); <- faded
            float blinkAlpha = 1;


            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, alpha * blinkAlpha);

            event.getGuiGraphics().blit(
                    ResourceLocation.parse("hackersandslashers:textures/screens/energy/energy_blink.png"),
                    posX + shakeX, posY + shakeY,
                    0, 0,
                    textureWidth, textureHeight,
                    textureWidth, textureHeight
            );

            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        }

        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
    }

    private static void renderGlintEffect(RenderGuiEvent.Pre event, int x, int y, int width, int height, float alpha) {
//        long time = System.currentTimeMillis();
//
//        long offset = time % 2000;
//
//        double smoothX = ((double) offset / 2000.0) * (width * 2) - width;
//
//        int stepSize = 7;
//
//        int steppedX = (int) (Math.floor(smoothX / stepSize) * stepSize);
//
//        Window window = Minecraft.getInstance().getWindow();
//        double scale = window.getGuiScale();
//
//        RenderSystem.enableScissor(
//                (int) (x * scale),
//                (int) (window.getHeight() - ((y + height) * scale)),
//                (int) (width * scale),
//                (int) (height * scale)
//        );
//
//        RenderSystem.setShaderColor(1.0f, 1.0f, 0.6f, alpha * 0.6f);
//
//        event.getGuiGraphics().blit(
//                ResourceLocation.parse("hackersandslashers:textures/screens/energy/energy_glint.png"),
//                x + steppedX, y,
//                0, 0,
//                width, height,
//                width, height
//        );
//
//        RenderSystem.disableScissor();
//        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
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
