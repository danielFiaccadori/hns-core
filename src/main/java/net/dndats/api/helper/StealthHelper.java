package net.dndats.api.helper;

import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.world.entity.player.Player;

public class StealthHelper {

    public static boolean isStealthy(Player player) {
        return PlayerHelper.getVisibilityLevel(player) < 100;
    }

    public static double getStealthiness(Player player) {
        return PlayerHelper.getVisibilityLevel(player);
    }

}
