package net.dndats.api.helper;

import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.world.entity.player.Player;

public class StealthHelper {

    /**
     * <b>Obtain stealth status of a player</b>
     * <p>Gets if a player is either stealth or not</p>
     *
     * @param player: the player in context
     */
    public static boolean isStealthy(Player player) {
        return PlayerHelper.getVisibilityLevel(player) < 100;
    }

    /**
     * <b>Gets stealthiness level of a player</b>
     * <p>Obtains the data value <span color="d8ff00">visibilityLevel</span> of the player</p>
     *
     * @param player: the player in context
     */
    public static double getStealthiness(Player player) {
        return PlayerHelper.getVisibilityLevel(player);
    }

}
