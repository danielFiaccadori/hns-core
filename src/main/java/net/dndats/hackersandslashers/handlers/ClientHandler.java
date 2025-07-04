package net.dndats.hackersandslashers.handlers;


import com.mojang.datafixers.util.Either;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.client.viewport.CameraShake;
import net.dndats.hackersandslashers.client.viewport.Overlay;
import net.dndats.hackersandslashers.client.viewport.StealthClientManager;
import net.dndats.hackersandslashers.config.StealthoMeterStyle;
import net.dndats.hackersandslashers.impl.combat.mechanics.stealth.StealthPvp;
import net.dndats.hackersandslashers.impl.tooltips.StatTooltipComponent;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.Minecraft;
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

    @SubscribeEvent
    public static void renderShadowForm(RenderPlayerEvent.Pre event) {
        StealthPvp.renderShadowForm(event);
    }

    @SubscribeEvent
    public static void updateShadowFormStatus(ClientTickEvent.Pre event) {
        StealthPvp.updateShadowFormStatus(event);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        StealthPvp.calculatePvpAlertLevel();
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
        StealthClientManager.updateAnimation();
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
