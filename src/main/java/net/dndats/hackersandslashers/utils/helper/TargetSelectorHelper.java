package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.api.combat.mechanics.targeting.CombatStats;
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

    public static CombatStats getTarget(Player player, Mob mob) {
        return mob.getData(ModData.MOB_DETECTABILITY).queryTargets().get(player);
    }

    public static boolean containsTarget(Player player, Mob mob) {
        return mob.getData(ModData.MOB_DETECTABILITY).queryTargets().containsKey(player);
    }

    public static void clearTargets(Mob mob) {
        mob.getData(ModData.MOB_DETECTABILITY).clearTargets();
    }

    public static HashMap<Player, CombatStats> getTargets(Mob mob) {
        return mob.getData(ModData.MOB_DETECTABILITY).queryTargets();
    }

    public static boolean hasAggroLeader(Mob mob) {
        return mob.getData(ModData.MOB_DETECTABILITY).queryTargets().entrySet().stream().anyMatch(playerCombatStatsEntry ->
                playerCombatStatsEntry.getValue().isAggroLeader());
    }

    public static void setAggroLeader(Player player, Mob mob, boolean is) {
        mob.getData(ModData.MOB_DETECTABILITY).queryTargets().get(player).setAggroLeader(is);
    }

    public static boolean isAggroLeader(Player player, Mob mob) {
        return mob.getData(ModData.MOB_DETECTABILITY).queryTargets().get(player).isAggroLeader();
    }

    public static boolean hasTargets(Mob mob) {
        return !mob.getData(ModData.MOB_DETECTABILITY).queryTargets().isEmpty();
    }

}
