package net.dndats.hackersandslashers.client.viewport;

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
     * This method renders the detection overlay when the player sneaks.
     * @param event: The event triggered to display the overlay.
     */

    public static void renderDetectionOverlay(RenderGuiEvent.Pre event) {
        // Get the local player instance (client-side only).
        Player player = Minecraft.getInstance().player;
        if (player == null) return; // Exit if no player instance is available (e.g., in certain menus).

        // Check if the overlay should render.
        if (canRender(player)) {
            // Get the player's visibility level and render the appropriate overlay texture.
            int visibilityLevel = PlayerHelper.getVisibilityLevel(player);

            // Render overlays based on visibility level in increments of 10.
            if (visibilityLevel > 90) {
                OverlayHelper.renderOverlay(event, "hackersandslashers:textures/screens/alert_90.png", player);
            } else if (visibilityLevel > 80) {
                OverlayHelper.renderOverlay(event, "hackersandslashers:textures/screens/alert_80.png", player);
            } else if (visibilityLevel > 70) {
                OverlayHelper.renderOverlay(event, "hackersandslashers:textures/screens/alert_70.png", player);
            } else if (visibilityLevel > 60) {
                OverlayHelper.renderOverlay(event, "hackersandslashers:textures/screens/alert_60.png", player);
            } else if (visibilityLevel > 50) {
                OverlayHelper.renderOverlay(event, "hackersandslashers:textures/screens/alert_50.png", player);
            } else if (visibilityLevel > 40) {
                OverlayHelper.renderOverlay(event, "hackersandslashers:textures/screens/alert_40.png", player);
            } else if (visibilityLevel > 30) {
                OverlayHelper.renderOverlay(event, "hackersandslashers:textures/screens/alert_30.png", player);
            } else if (visibilityLevel > 20) {
                OverlayHelper.renderOverlay(event, "hackersandslashers:textures/screens/alert_20.png", player);
            } else if (visibilityLevel > 10) {
                OverlayHelper.renderOverlay(event, "hackersandslashers:textures/screens/alert_10.png", player);
            } else {
                OverlayHelper.renderOverlay(event, "hackersandslashers:textures/screens/alert_10.png", player);
            }
        }
    }


    /**
     * Determines if the overlay can render based on the player's state.
     * @param player: The player instance.
     * @return true if the player is sneaking; false otherwise.
     */

    private static boolean canRender(Player player) {
        return player.isCrouching(); // Only render the overlay if the player is sneaking.
    }

}
