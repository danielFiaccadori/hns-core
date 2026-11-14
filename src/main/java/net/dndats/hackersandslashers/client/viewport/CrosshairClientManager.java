package net.dndats.hackersandslashers.client.viewport;

import net.dndats.hackersandslashers.handlers.keybinds.DefenseKeybindHandler;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class CrosshairClientManager {

    public record CrosshairProfile(String texture, String trackSource) {}

    private static CrosshairProfile activeProfile = null;

    /**
     * Sets the active custom crosshair profile to be tracked and rendered.
     *
     * @param texture     Resource location path to the crosshair icon.
     * @param trackSource Cooldown identifier to query dynamically (e.g. $bash_cooldown).
     */
    public static void setActiveProfile(String texture, String trackSource) {
        activeProfile = new CrosshairProfile(texture, trackSource);
    }

    /**
     * Returns the currently active crosshair profile.
     *
     * @return The active CrosshairProfile or null if none is configured.
     */
    public static CrosshairProfile getActiveProfile() {
        return activeProfile;
    }

    /**
     * Clears the active crosshair profile.
     */
    public static void clearActiveProfile() {
        activeProfile = null;
    }

    /**
     * Resolves the current cooldown percentage for the active crosshair profile.
     *
     * @param player The client player instance.
     * @return Current cooldown progress from 0.0 to 100.0 (100.0 = ready).
     */
    public static double getActiveCooldownPercent(Player player) {
        if (activeProfile == null || activeProfile.trackSource() == null || player == null) {
            return 100.0;
        }

        String source = activeProfile.trackSource();
        if ("$bash_cooldown".equalsIgnoreCase(source)) {
            return ComboManager.getBashCooldownPercent(player);
        }
        if ("$parry_cooldown".equalsIgnoreCase(source)) {
            return DefenseKeybindHandler.getCurrentParryCooldownPercent();
        }

        return 100.0;
    }

    /**
     * Evaluates whether the custom crosshair should be rendered on the HUD.
     *
     * @param player The client player instance.
     * @return True if the player is holding a shield, has an active profile, and is in cooldown.
     */
    public static boolean shouldRender(Player player) {
        if (activeProfile == null || player == null) {
            return false;
        }

        boolean holdingShield = ItemHelper.isShield(player.getMainHandItem()) || ItemHelper.isShield(player.getOffhandItem());
        if (!holdingShield) {
            return false;
        }

        return getActiveCooldownPercent(player) < 100.0;
    }
}
