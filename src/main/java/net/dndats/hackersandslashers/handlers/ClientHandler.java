package net.dndats.hackersandslashers.handlers;


import com.mojang.datafixers.util.Either;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.client.rendering.StealthModeBufferSource;
import net.dndats.hackersandslashers.client.viewport.CameraShake;
import net.dndats.hackersandslashers.client.viewport.Overlay;
import net.dndats.hackersandslashers.client.viewport.StealthOMeterManager;
import net.dndats.hackersandslashers.config.StealthoMeterStyle;
import net.dndats.hackersandslashers.impl.tooltips.StatTooltipComponent;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class ClientHandler {

    private static final float SHADOW_FORM_ALPHA = 0.01f;
    private static final float TRANSITION_SPEED = 0.15f;

    private static boolean isRenderingShadowForm = false;


    @SubscribeEvent
    public static void renderShadowForm(RenderPlayerEvent.Pre event) {
        if (isRenderingShadowForm) return;

        Player player = event.getEntity();
        float currentAlpha = StealthOMeterManager.getAlpha(player.getUUID());

        if (currentAlpha < 1.0f) {
            event.setCanceled(true);

            var renderer = event.getRenderer();
            var poseStack = event.getPoseStack();
            var multiBufferSource = event.getMultiBufferSource();
            int packedLight = event.getPackedLight();
            float partialTick = event.getPartialTick();

            MultiBufferSource shadowBuffer = new StealthModeBufferSource(multiBufferSource, currentAlpha);

            try {
                isRenderingShadowForm = true;
                renderer.render((AbstractClientPlayer) player, player.getYRot(), partialTick, poseStack, shadowBuffer, packedLight);
            } finally {
                isRenderingShadowForm = false;
            }
        }
    }

    @SubscribeEvent
    public static void updateShadowFormStatus(ClientTickEvent.Pre event) {
        LocalPlayer observerPlayer = Minecraft.getInstance().player;
        if (observerPlayer == null) {
            return;
        } else {
            observerPlayer.level();
        }

        for (Player player : observerPlayer.level().players()) {
            if (player.getUUID().equals(observerPlayer.getUUID())) {
                continue;
            }

            boolean shouldBeInStealth = player.isCrouching()
                    && !StealthHelper.isOnFov(observerPlayer, player, 180)
                    && StealthOMeterManager.canUsePvpStealth(observerPlayer, player);

            float targetAlpha = shouldBeInStealth ? SHADOW_FORM_ALPHA : 1.0f;

            float currentAlpha = StealthOMeterManager.getAlpha(player.getUUID());

            float newAlpha = Mth.lerp(TRANSITION_SPEED, currentAlpha, targetAlpha);

            if (Mth.abs(targetAlpha - newAlpha) < 0.005f) {
                newAlpha = targetAlpha;
            }

            StealthOMeterManager.update(player.getUUID(), newAlpha);
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        StealthOMeterManager.calculatePvpAlertLevel();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onGatherTooltipComponents(RenderTooltipEvent.GatherComponents event) {
        ItemStack stack = event.getItemStack();
        Player player = Minecraft.getInstance().player;

        if (player != null && (ItemHelper.isMeleeWeapon(stack) || ItemHelper.isRangedWeapon(stack))) {
            var tooltipElements = event.getTooltipElements();

            int desiredIndex;

            if (ModList.get().isLoaded("legendarytooltips")) {
                desiredIndex = 3;
            } else {
                desiredIndex = 1;
            }

            int insertionIndex = Math.min(desiredIndex, tooltipElements.size());

            event.getTooltipElements().add(insertionIndex, Either.right(new StatTooltipComponent(stack, player)));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void renderOverlay(RenderGuiEvent.Pre event) {
        StealthOMeterManager.updateAnimation();
        Overlay.renderDetectionOverlay(event);
        Overlay.renderCooldownOverlay(event);
    }

    @SubscribeEvent
    public static void cancelCrosshairRender(RenderGuiLayerEvent.Pre event) {
        if (Minecraft.getInstance().player == null || !HackersAndSlashers.serverConfig.enable_stealth_system) return;
        if (HackersAndSlashersClient.config.stealtho_meter_style == StealthoMeterStyle.CROSSHAIR) {
            if (Minecraft.getInstance().player.isCrouching() && Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
                if (event.getName() == VanillaGuiLayers.CROSSHAIR) {
                    event.setCanceled(true);
                }
            }
        }
    }

    @SubscribeEvent
    public static void renderCameraShake(ViewportEvent.ComputeCameraAngles event) {
        CameraShake.computeCameraAngles(event);
    }

}
