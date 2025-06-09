package net.dndats.api.helper;

import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.world.entity.player.Player;

public class ParryHelper {

    public static boolean isParrying(Player player) {
        return PlayerHelper.isParrying(player);
    }

}
