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

    public static void setActiveProfile(String texture, String trackSource) {
        activeProfile = new CrosshairProfile(texture, trackSource);
    }

    public static CrosshairProfile getActiveProfile() {
        return activeProfile;
    }

    public static void clearActiveProfile() {
        activeProfile = null;
    }

    public static double getActiveCooldownPercent(Player player) {
        if (activeProfile == null || activeProfile.trackSource() == null || player == null) {
            return 100.0;
        }

        String source = activeProfile.trackSource();
        if ("$parry_cooldown".equalsIgnoreCase(source)) {
            return DefenseKeybindHandler.getCurrentParryCooldownPercent();
        }

        return 100.0;
    }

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
