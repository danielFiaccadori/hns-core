package net.dndats.hackersandslashers.events;


import com.mojang.blaze3d.systems.RenderSystem;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.tooltips.TooltipBuilder;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.client.viewport.CameraShake;
import net.dndats.hackersandslashers.client.viewport.Overlay;
import net.dndats.hackersandslashers.config.StealthoMeterStyle;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class ClientHandler {

    /**
     * Handles all events related to the client
     */

    @SubscribeEvent
    public static void changesItemTooltip(ItemTooltipEvent event) {
        TooltipBuilder.buildTooltip(event);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void renderOverlay(RenderGuiEvent.Pre event) {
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
