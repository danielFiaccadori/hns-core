package net.dndats.hackersandslashers.utils.helper;
import net.dndats.hackersandslashers.config.ClientConfig;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.client.viewport.CameraEffects;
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
import net.dndats.hackersandslashers.impl.combat.mechanics.ultimate.UltimateManager;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.minecraft.tags.FluidTags;
import java.util.Random;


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
     * Renders the Stealth'o Meter(that stealth eye <3) overlay on screen
     */

    public static void renderStealthOMeterOverlay(RenderGuiEvent.Pre event, String filepath, Player player) {
        Window window = Minecraft.getInstance().getWindow();
        double scale = window.getGuiScale();
        int width = (int) (window.getScreenWidth() / scale);
        int height = (int) (window.getScreenHeight() / scale);

        int textureSize = 15;
        int halfTexture = textureSize / 2;

        int posX = (width / 2) - halfTexture - 1;
        int posY;

        if (ClientConfig.STEALTHO_METER_STYLE.get() == StealthoMeterStyle.CROSSHAIR) {
            posY = (height / 2) - textureSize + 7;
        } else {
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

    public static void renderEnergyOverlay(RenderGuiEvent.Pre event, double currentEnergy, Player player, float alpha, boolean isStaggered, int barColor) {
        Window window = Minecraft.getInstance().getWindow();
        double scale = window.getGuiScale();
        int width = (int) (window.getScreenWidth() / scale);
        int height = (int) (window.getScreenHeight() / scale);

        int textureWidth = 17;
        int textureHeight = 7;
        int spacing = -1;
        int offsetX = ClientConfig.ENERGY_BAR_OFFSET_X.get();
        int offsetY = ClientConfig.ENERGY_BAR_OFFSET_Y.get();

        int startX = (width / 2) + offsetX;
        int posY = height + offsetY;

        boolean hasBubbles = player.isEyeInFluid(FluidTags.WATER) || player.getAirSupply() < player.getMaxAirSupply();
        boolean isNearVanillaPosition = Math.abs(offsetX - 10) < 40 && Math.abs(offsetY - (-48)) < 30;
        if (hasBubbles && isNearVanillaPosition) {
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
                Random random = new Random(seed);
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

        if (isStaggered) {
            RenderSystem.setShaderColor(1.0f, 0.2f, 0.2f, alpha);
        } else if (hasHunger) {
            RenderSystem.setShaderColor(0.6f, 0.8f, 0.6f, alpha);
        } else {
            RenderSystem.setShaderColor(0.7f, 0.1f, 1.0f, alpha); // Roxo neon
        }

        for (int i = 0; i < 5; i++) {
            double energyOffset = (4 - i) * 20.0;
            double podEnergy = currentEnergy - energyOffset;

            String podTexture;
            if (podEnergy <= 0) {
                podTexture = "hackersandslashers:textures/screens/energy/energy_empty.png";
            } else if (podEnergy < 20) {
                podTexture = "hackersandslashers:textures/screens/energy/energy_1.png";
            } else {
                podTexture = "hackersandslashers:textures/screens/energy/energy_2.png";
            }

            int podX = startX + i * (textureWidth + spacing);

            event.getGuiGraphics().blit(
                    ResourceLocation.parse(podTexture),
                    podX + shakeX, posY + shakeY,
                    0, 0,
                    textureWidth, textureHeight,
                    textureWidth, textureHeight
            );

            if (podEnergy > 0) {
                RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
                
                float podOpacity = 1.0f - (i * 0.15f);
                RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, alpha * podOpacity);

                String lightmapTexture = podEnergy < 20 ? "hackersandslashers:textures/screens/energy/energy_1_lightmap.png" : "hackersandslashers:textures/screens/energy/energy_2_lightmap.png";

                event.getGuiGraphics().blit(
                        ResourceLocation.parse(lightmapTexture),
                        podX + shakeX, posY + shakeY,
                        0, 0,
                        textureWidth, textureHeight,
                        textureWidth, textureHeight
                );

                RenderSystem.defaultBlendFunc();
                if (isStaggered) {
                    RenderSystem.setShaderColor(1.0f, 0.2f, 0.2f, alpha);
                } else if (hasHunger) {
                    RenderSystem.setShaderColor(0.6f, 0.8f, 0.6f, alpha);
                } else {
                    RenderSystem.setShaderColor(0.7f, 0.1f, 1.0f, alpha);
                }
            }
        }

        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
    }

    public static void renderStyleMeterOverlay(RenderGuiEvent.Pre event, byte stylePoints, Player player, float alpha) {
        if (stylePoints <= 0) return;

        Window window = Minecraft.getInstance().getWindow();
        double scale = window.getGuiScale();
        int width = (int) (window.getScreenWidth() / scale);
        int height = (int) (window.getScreenHeight() / scale);

        int textureWidth = 16;
        int textureHeight = 3;
        int spacing = 1; 
        int offsetX = ClientConfig.ENERGY_BAR_OFFSET_X.get();
        int offsetY = ClientConfig.ENERGY_BAR_OFFSET_Y.get();

        int startX = (width / 2) + offsetX + 2;
        int energyPosY = height + offsetY;
        boolean hasBubbles = player.isEyeInFluid(FluidTags.WATER) || player.getAirSupply() < player.getMaxAirSupply();
        boolean isNearVanillaPosition = Math.abs(offsetX - 10) < 40 && Math.abs(offsetY - (-48)) < 30;
        if (hasBubbles && isNearVanillaPosition) {
            energyPosY -= 10;
        }

        int posY = energyPosY - 4; // 1 pixel above the 7px high energy pod. Style pod is 3px high. 

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        boolean isUltimateActive = UltimateManager.isUltimateActive(player);
        if (isUltimateActive) {
            RenderSystem.setShaderColor(1.0f, 0.8f, 0.0f, alpha); // Dourado
        } else {
            RenderSystem.setShaderColor(0.7f, 0.1f, 1.0f, alpha); // Roxo neon
        }

        boolean isAnimating = UltimateManager.isAnimatingBounce();

        int fullPods = stylePoints / 20;

        for (int i = 0; i < fullPods && i < 5; i++) {
            int podX = startX + i * (textureWidth + spacing);

            PoseStack poseStack = event.getGuiGraphics().pose();
            poseStack.pushPose();
            
            // Animation for the last acquired pod
            if (isAnimating && i == fullPods - 1) {
                long elapsed = System.currentTimeMillis() - UltimateManager.getLastStyleGainTime();
                float progress = Math.min(1.0f, elapsed / 300.0f);
                float scaleBump = (float) Math.sin(progress * Math.PI) * 0.8f; // peaks at 1.8x height
                float scaleY = 1.0f + scaleBump;

                // translate to bottom-center of the pod to scale from there
                poseStack.translate(podX + (textureWidth / 2.0f), posY + textureHeight, 0);
                poseStack.scale(1.0f, scaleY, 1.0f);
                poseStack.translate(-(podX + (textureWidth / 2.0f)), -(posY + textureHeight), 0);
            }

            event.getGuiGraphics().blit(
                    ResourceLocation.parse("hackersandslashers:textures/screens/style/style_meter20.png"),
                    podX, posY,
                    0, 0,
                    textureWidth, textureHeight,
                    textureWidth, textureHeight
            );
            
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            
            float podOpacity = 0.4f + (i * 0.15f);
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, alpha * podOpacity);
            
            event.getGuiGraphics().blit(
                    ResourceLocation.parse("hackersandslashers:textures/screens/style/style_lightmap.png"),
                    podX, posY,
                    0, 0,
                    textureWidth, textureHeight,
                    textureWidth, textureHeight
            );
            
            RenderSystem.defaultBlendFunc();
            if (isUltimateActive) {
                RenderSystem.setShaderColor(1.0f, 0.8f, 0.0f, alpha);
            } else {
                RenderSystem.setShaderColor(0.7f, 0.1f, 1.0f, alpha);
            }

            poseStack.popPose();
        }

        boolean isUltimateReadyOrActive = stylePoints >= 100 || isUltimateActive;
        if (isUltimateReadyOrActive) {
            long time = System.currentTimeMillis();
            int frameDuration = 50; // 50ms por quadro = bem rápido
            int numFrames = 6;
            int cycleDuration = 3000; // Toca a cada 3 segundos
            int cycleTime = (int) (time % cycleDuration);
            int totalAnimationTime = frameDuration * numFrames;
            
            if (cycleTime < totalAnimationTime) {
                int currentFrame = cycleTime / frameDuration;
                float uOffset = currentFrame * 85.0f;
                
                RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
                RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, alpha);
                
                int activeWidth = Math.min(85, fullPods * 17);
                
                if (activeWidth > 0) {
                    event.getGuiGraphics().blit(
                            ResourceLocation.parse("hackersandslashers:textures/screens/style/style_glint.png"),
                            startX, posY,
                            uOffset, 0,
                            activeWidth, 3,
                            510, 3
                    );
                }
                
                RenderSystem.defaultBlendFunc();
            }
        }

        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
    }

    /**
     * Renders the Upper parry cooldown layer overlay on screen.
     */

    /**
     * Renders a dynamic crosshair with background silhouette and filled cooldown progress.
     *
     * @param event           The GUI render event.
     * @param filepath        The texture resource location.
     * @param player          The client player.
     * @param cooldownPercent Current cooldown progress from 0.0 to 100.0.
     */
    public static void renderDynamicCrosshair(RenderGuiEvent.Pre event, String filepath, Player player, double cooldownPercent) {
        if (player == null || filepath == null || filepath.isEmpty()) return;

        Window window = Minecraft.getInstance().getWindow();
        double scale = window.getGuiScale();
        int width = (int) (window.getScreenWidth() / scale);
        int height = (int) (window.getScreenHeight() / scale);

        int textureSize = 10;
        int halfTexture = textureSize / 2;
        int posX = (width / 2) - halfTexture;
        int posY = (height / 2) - halfTexture;

        float[] color = player.hasEffect(ModMobEffects.STAGGER) ? new float[]{1.0f, 0.0f, 0.0f} : new float[]{1.0f, 1.0f, 1.0f};

        renderOverlay(event, filepath, player, posX, posY, textureSize, 0.25f, color, () ->
                RenderSystem.blendFuncSeparate(
                        GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR,
                        GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR,
                        GlStateManager.SourceFactor.ONE,
                        GlStateManager.DestFactor.ZERO
                )
        );

        int fillHeight = (int) Math.round(textureSize * (Math.clamp(cooldownPercent, 0.0, 100.0) / 100.0));
        if (fillHeight > 0) {
            int yOffset = textureSize - fillHeight;
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.blendFuncSeparate(
                    GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR,
                    GlStateManager.SourceFactor.ONE,
                    GlStateManager.DestFactor.ZERO
            );
            RenderSystem.setShaderColor(color[0], color[1], color[2], 1.0f);

            event.getGuiGraphics().blit(
                    ResourceLocation.parse(filepath),
                    posX, posY + yOffset, 0, yOffset,
                    textureSize, fillHeight,
                    textureSize, textureSize
            );

            RenderSystem.depthMask(true);
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
    }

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

    public static void renderParryVignette(RenderGuiEvent.Pre event) {
        // Disabled: white screen flash removed for cleaner AAA visual feedback
    }

    public static void renderDamageVignette(RenderGuiEvent.Pre event) {
        CameraEffects.renderDamageVignette(event);
    }

    /**
     * Renders a preview of the Energy Bar and Style Meter for the HUD editor screen.
     *
     * @param graphics The GUI graphics context.
     * @param startX   The X position on screen.
     * @param posY     The Y position on screen.
     * @param alpha    The opacity of the preview.
     */
    public static void renderEnergyPreview(GuiGraphics graphics, int startX, int posY, float alpha) {
        int textureWidth = 17;
        int textureHeight = 7;
        int spacing = -1;

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);

        // 1. Render Style Meter Pods (5 full pods above energy bar)
        RenderSystem.setShaderColor(0.7f, 0.1f, 1.0f, alpha);
        int styleWidth = 16;
        int styleHeight = 3;
        int styleSpacing = 1;
        int styleStartX = startX + 2;
        int stylePosY = posY - 4;

        for (int i = 0; i < 5; i++) {
            int podX = styleStartX + i * (styleWidth + styleSpacing);
            graphics.blit(
                    ResourceLocation.parse("hackersandslashers:textures/screens/style/style_meter20.png"),
                    podX, stylePosY,
                    0, 0,
                    styleWidth, styleHeight,
                    styleWidth, styleHeight
            );

            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            float podOpacity = 0.4f + (i * 0.15f);
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, alpha * podOpacity);

            graphics.blit(
                    ResourceLocation.parse("hackersandslashers:textures/screens/style/style_lightmap.png"),
                    podX, stylePosY,
                    0, 0,
                    styleWidth, styleHeight,
                    styleWidth, styleHeight
            );

            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(0.7f, 0.1f, 1.0f, alpha);
        }

        // 2. Render Energy Pods (4 full pods, 1 half pod preview)
        double previewEnergy = 90.0;
        RenderSystem.setShaderColor(0.7f, 0.1f, 1.0f, alpha);

        for (int i = 0; i < 5; i++) {
            double energyOffset = (4 - i) * 20.0;
            double podEnergy = previewEnergy - energyOffset;

            String podTexture;
            if (podEnergy <= 0) {
                podTexture = "hackersandslashers:textures/screens/energy/energy_empty.png";
            } else if (podEnergy < 20) {
                podTexture = "hackersandslashers:textures/screens/energy/energy_1.png";
            } else {
                podTexture = "hackersandslashers:textures/screens/energy/energy_2.png";
            }

            int podX = startX + i * (textureWidth + spacing);

            graphics.blit(
                    ResourceLocation.parse(podTexture),
                    podX, posY,
                    0, 0,
                    textureWidth, textureHeight,
                    textureWidth, textureHeight
            );

            if (podEnergy > 0) {
                RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
                float podOpacity = 1.0f - (i * 0.15f);
                RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, alpha * podOpacity);

                String lightmapTexture = podEnergy < 20
                        ? "hackersandslashers:textures/screens/energy/energy_1_lightmap.png"
                        : "hackersandslashers:textures/screens/energy/energy_2_lightmap.png";

                graphics.blit(
                        ResourceLocation.parse(lightmapTexture),
                        podX, posY,
                        0, 0,
                        textureWidth, textureHeight,
                        textureWidth, textureHeight
                );

                RenderSystem.defaultBlendFunc();
                RenderSystem.setShaderColor(0.7f, 0.1f, 1.0f, alpha);
            }
        }

        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
    }
}
