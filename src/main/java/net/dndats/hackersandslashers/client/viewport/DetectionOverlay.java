package net.dndats.hackersandslashers.client.viewport;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.config.StealthoMeterStyle;
import net.dndats.hackersandslashers.utils.OverlayHelper;
import net.dndats.hackersandslashers.utils.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

@OnlyIn(Dist.CLIENT)
public class DetectionOverlay {

    /**
     * Renders the detection overlay in the Crosshair style (change in the clientConfig menu if necessary).
     * @param event The event triggered to display the overlay.
     */

    public static void renderDetectionOverlay(RenderGuiEvent.Pre event) {
        if (HackersAndSlashersClient.config.stealtho_meter_style != StealthoMeterStyle.DISABLED) {
            Player player = Minecraft.getInstance().player;
            if (player == null || !canRender(player)) return;

            int visibilityLevel = PlayerHelper.getVisibilityLevel(player);
            String texturePath = getOverlayTexture(visibilityLevel);
            OverlayHelper.renderOverlay(event, texturePath, player);
        }
    }

    /**
     * Determines if the overlay can render based on the player's state.
     * @param player The player instance.
     * @return true if the player is sneaking; false otherwise.
     */

    private static boolean canRender(Player player) {
        return player.isCrouching();
    }

    /**
     * Gets the appropriate overlay texture path based on the visibility level.
     * @param visibilityLevel The player's visibility level.
     * @return The texture path for the overlay.
     */

    private static String getOverlayTexture(int visibilityLevel) {
        int[] thresholds = {10, 20, 30, 40, 50, 60, 70, 80, 90};
        String basePath;

        if (HackersAndSlashersClient.config.stealtho_meter_style == StealthoMeterStyle.CROSSHAIR) {
            basePath = "hackersandslashers:textures/screens/crosshair/alert_";
        } else {
            basePath = "hackersandslashers:textures/screens/legacy/alert_";
        }

        for (int threshold : thresholds) {
            if (visibilityLevel <= threshold) {
                return basePath + threshold + ".png";
            }
        }

        return basePath + "90.png";
    }

}
