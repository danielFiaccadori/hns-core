package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.api.combat.mechanics.targeting.AggroStats;
import net.dndats.hackersandslashers.common.setup.ModData;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;

public class TargetSelectorHelper {

    public static void getDebugStats(Player player, Mob mob) {
        player.sendSystemMessage(Component.literal(mob.getData(ModData.MOB_DETECTABILITY).queryTargets().get(player).getCombatStats()));
    }

    public static void addTarget(Player player, Mob mob) {
        mob.getData(ModData.MOB_DETECTABILITY).addTarget(player);
    }

    public static AggroStats getTarget(Player player, Mob mob) {
        return mob.getData(ModData.MOB_DETECTABILITY).queryTargets().get(player);
    }

    public static boolean containsTarget(Player player, Mob mob) {
        return mob.getData(ModData.MOB_DETECTABILITY).queryTargets().containsKey(player);
    }

    public static void clearTargets(Mob mob) {
        mob.getData(ModData.MOB_DETECTABILITY).clearTargets();
    }

    public static HashMap<Player, AggroStats> getTargets(Mob mob) {
        return mob.getData(ModData.MOB_DETECTABILITY).queryTargets();
    }

    public static boolean hasTargets(Mob mob) {
        return !mob.getData(ModData.MOB_DETECTABILITY).queryTargets().isEmpty();
    }

}
