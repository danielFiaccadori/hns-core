package net.dndats.api.helper;

import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.world.entity.player.Player;

public class ParryHelper {

    /**
     * <b>Gets parrying player</b>
     * <p>Obtains the data value <span color="d8ff00">isParrying</span> of the player</p>
     *
     * @param player: the player in context
     */
    public static boolean isParrying(Player player) {
        return PlayerHelper.isParrying(player);
    }

}
