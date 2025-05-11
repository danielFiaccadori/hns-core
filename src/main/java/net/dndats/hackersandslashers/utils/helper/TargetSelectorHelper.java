package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.combat.mechanics.targeting.CombatStats;
import net.dndats.hackersandslashers.api.combat.mechanics.targeting.TargetSelector;
import net.dndats.hackersandslashers.common.setup.ModData;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

public class TargetSelectorHelper {

    public static String getDebugStats(Player player, Mob mob) {
        try {
            return mob.getData(ModData.MOB_DATA).queryTargets().get(player).getCombatStats() + "\nCurrent targets:\n" +
                    getTargetAsString(mob);
        } catch (NullPointerException e) {
            return "Any data";
        }
    }

    public static String getTargetAsString(Mob mob) {
        if (!TargetSelectorHelper.hasTargets(mob)) {
            return "No targets.";
        }

        StringBuilder builder = new StringBuilder("Targets:\n");

        TargetSelectorHelper.getTargets(mob).forEach((player, stats) -> {
            if (PlayerHelper.getVisibilityLevel(player) > 60) {
                builder.append("• ")
                        .append(player.getName().getString())
                        .append(" - Threat: ")
                        .append(String.format("%.2f", stats.getThreatLevel()))
                        .append("\n");
            } else {
                builder.append("• ")
                        .append(player.getName().getString())
                        .append(" - Threat: ")
                        .append(String.format("%.2f", stats.getThreatLevel()))
                        .append("(?)")
                        .append("\n");
            }
        });

        return builder.toString();
    }


    public static void addTarget(Player player, Mob mob) {
        mob.getData(ModData.MOB_DATA).addTarget(player);
    }

    public static CombatStats getTarget(Player player, Mob mob) {
        return mob.getData(ModData.MOB_DATA).queryTargets().get(player);
    }

    public static boolean containsTarget(Player player, Mob mob) {
        return mob.getData(ModData.MOB_DATA).queryTargets().containsKey(player);
    }

    public static void clearTargets(Mob mob) {
        mob.getData(ModData.MOB_DATA).clearTargets();
    }

    public static HashMap<Player, CombatStats> getTargets(Mob mob) {
        return mob.getData(ModData.MOB_DATA).queryTargets();
    }

    public static boolean hasAggroLeader(Mob mob) {
        return mob.getData(ModData.MOB_DATA).queryTargets().entrySet().stream().anyMatch(playerCombatStatsEntry ->
                playerCombatStatsEntry.getValue().isAggroLeader());
    }

    public static void setAggroLeader(Player player, Mob mob, boolean is) {
        mob.getData(ModData.MOB_DATA).queryTargets().get(player).setAggroLeader(is);
        HackersAndSlashers.LOGGER.info("Aggro leader is now {}", player.getName().getString());
    }

    public static boolean isAggroLeader(Player player, Mob mob) {
        return mob.getData(ModData.MOB_DATA).queryTargets().get(player).isAggroLeader();
    }

    public static boolean hasTargets(Mob mob) {
        return !mob.getData(ModData.MOB_DATA).queryTargets().isEmpty();
    }

}
