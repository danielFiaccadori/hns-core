package net.dndats.hackersandslashers.impl.combat.mechanics.ultimate;

import net.minecraft.world.entity.player.Player;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;

public class UltimateHelper {

    public static void addStylePoints(Player player, byte amount) {
        if (player.level().isClientSide()) return;
        if (UltimateManager.isUltimateActive(player)) return;
        if (PlayerHelper.isMounted(player)) return;

        UltimateManager.onCombatEngaged(player);

        byte currentStyle = UltimateManager.getStylePoints(player);
        byte newStyle = (byte) Math.min(100, currentStyle + amount);
        
        if (newStyle != currentStyle) {
            UltimateManager.setStylePoints(player, newStyle);
        }
    }
}
