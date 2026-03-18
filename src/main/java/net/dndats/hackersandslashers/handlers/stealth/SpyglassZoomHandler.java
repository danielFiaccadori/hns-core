package net.dndats.hackersandslashers.handlers.stealth;

import com.mojang.blaze3d.shaders.Uniform;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModSounds;
import net.dndats.hackersandslashers.mixin.accessor.PostChainAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.SpyglassItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

import java.util.List;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class SpyglassZoomHandler {

    private static float currentZoomFactor = 1f;

    private static final float ZOOM_SENSITIVITY = 0.5f;
    private static final float MIN_ZOOM = 0.5f;
    private static final float MAX_ZOOM = 4.0f;

    private static int blurTicksRemaining = 0;
    private static final int BLUR_TOTAL_DURATION = 8;
    private static final int BLUR_FADE_IN_TICKS = 3;
    private static final int BLUR_FADE_OUT_TICKS = 5;
    private static final float MAX_BLUR_RADIUS = 10.0f;

    private static final ResourceLocation BLUR_SHADER = ResourceLocation.withDefaultNamespace("shaders/post/blur.json");

    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
//        Player player = Minecraft.getInstance().player;
//        boolean isFirstPerson = Minecraft.getInstance().options.getCameraType().isFirstPerson();
//
//        if (player != null && player.isScoping() && isFirstPerson) {
//            double scrollDelta = event.getScrollDeltaY();
//
//            if (currentZoomFactor < MAX_ZOOM && currentZoomFactor > MIN_ZOOM) {
//                player.level().playLocalSound(
//                        player.getX(), player.getY(), player.getZ(),
//                        ModSounds.SPYGLASS_ZOOM.get(),
//                        player.getSoundSource(),
//                        0.1f,
//                        1.75f - currentZoomFactor / 20,
//                        false
//                );
//                blurTicksRemaining = 5;
//            }
//
//            currentZoomFactor -= (float) (scrollDelta * ZOOM_SENSITIVITY);
//            currentZoomFactor = Mth.clamp(currentZoomFactor, MIN_ZOOM, MAX_ZOOM);
//
//            event.setCanceled(true);
//        }
    }

    @SubscribeEvent
    public static void controlShader(RenderLevelStageEvent event) {
//        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
//
//        GameRenderer gameRenderer = Minecraft.getInstance().gameRenderer;
//        PostChain blurEffect = gameRenderer.currentEffect();
//
//        boolean blurIsActive = blurEffect != null && blurEffect.getName().equals(BLUR_SHADER.toString());
//
//        if (blurTicksRemaining > 0) {
//            if (!blurIsActive) {
//                gameRenderer.loadEffect(BLUR_SHADER);
//                blurEffect = gameRenderer.currentEffect();
//                if (blurEffect == null) return;
//            }
//
//            float finalRadiusValue = getFinalBlurRadiusValue();
//
//            PostChainAccessor accessor = (PostChainAccessor) blurEffect;
//            List<PostPass> passes = accessor.getPasses();
//
//            for (PostPass pass : passes) {
//                Uniform radiusUniform = pass.getEffect().getUniform("Radius");
//                if (radiusUniform != null) {
//                    radiusUniform.set(finalRadiusValue);
//                }
//            }
//
//        }
//        else {
//            if (blurIsActive) {
//                gameRenderer.shutdownEffect();
//            }
//        }
    }

    public static float getCurrentZoomFactor() {
        return currentZoomFactor;
    }

    private static float getFinalBlurRadiusValue() {
        float fadeAlpha;

        int ticksPassed = BLUR_TOTAL_DURATION - blurTicksRemaining;

        if (ticksPassed < BLUR_FADE_IN_TICKS) {
            fadeAlpha = (float)ticksPassed / (float)BLUR_FADE_IN_TICKS;
        }

        else if (blurTicksRemaining < BLUR_FADE_OUT_TICKS) {
            fadeAlpha = (float)blurTicksRemaining / (float)BLUR_FADE_OUT_TICKS;
        }
        else {
            fadeAlpha = 1.0f;
        }

        float inputRange = MAX_ZOOM - MIN_ZOOM;
        float normalizedZoom = (currentZoomFactor - MIN_ZOOM) / inputRange;

        float zoomBasedIntensity = 1.0f - normalizedZoom;

        return MAX_BLUR_RADIUS * zoomBasedIntensity * fadeAlpha;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
//        boolean isFirstPerson = Minecraft.getInstance().options.getCameraType().isFirstPerson();
//
//        if (blurTicksRemaining > 0) {
//            blurTicksRemaining--;
//        }
//        if (!isFirstPerson) {
//            // Don't change this!
//            currentZoomFactor = 1.0f;
//        }

    }

    @SubscribeEvent
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
//        Player player = Minecraft.getInstance().player;
//
//        if (player != null && player.isScoping()) {
//            double vanillaZoomedFov = event.getFOV();
//
//            event.setFOV(vanillaZoomedFov * currentZoomFactor);
//        }
    }

    @SubscribeEvent
    public static void onStopUsingItem(LivingEntityUseItemEvent.Stop event) {
//        Player player = Minecraft.getInstance().player;
//
//        if (event.getEntity() == player && player.getUseItem().getItem() instanceof SpyglassItem) {
//            currentZoomFactor = 1.0f;
//            blurTicksRemaining = 0;
//        }
    }

}
