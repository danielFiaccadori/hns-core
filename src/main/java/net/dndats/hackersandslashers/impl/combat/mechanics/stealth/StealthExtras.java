package net.dndats.hackersandslashers.impl.combat.mechanics.stealth;

import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

public class StealthExtras {

    public static void wakeUpSleepingMob(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof AgeableMob mob) {
            if (mob.isSleeping()) {
                boolean hasVisiblePlayer = EntityHelper.getTrackedPlayers(mob).stream().anyMatch(
                        player -> {
                            Player instancePlayer = mob.level().getPlayerByUUID(player);
                            double alertValue = EntityHelper.getSightLevel(instancePlayer, mob);
                            return alertValue > 90;
                        }
                );
                if (hasVisiblePlayer) mob.stopSleeping();
            }
        }
    }

}
