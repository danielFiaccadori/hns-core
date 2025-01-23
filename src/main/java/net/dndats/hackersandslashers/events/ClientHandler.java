package net.dndats.hackersandslashers.events;


import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.viewport.CameraShake;
import net.dndats.hackersandslashers.client.viewport.DetectionOverlay;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class ClientHandler {

    /**
     * Handles all events related to the client
     */

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void renderOverlay(RenderGuiEvent.Pre event) {
        DetectionOverlay.renderDetectionOverlay(event);
    }

    @SubscribeEvent
    public static void renderCameraShake(ViewportEvent.ComputeCameraAngles event) {
        CameraShake.computeCameraAngles(event);
    }

}
