package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.common.network.packets.S2C_PacketUpdateDebuggerData;
import net.dndats.hackersandslashers.impl.combat.mechanics.targeting.CombatStats;
import net.dndats.hackersandslashers.common.setup.ModData;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;

public class TargetSelectorHelper {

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

    public static boolean isFriendly(Mob mob, Player player) {
        if (mob == null || player == null) {
            return false;
        }

        if (mob instanceof TamableAnimal tamableAnimal) {
            if (tamableAnimal.isOwnedBy(player)) {
                return true;
            }
        }

        if (mob.isAlliedTo(player)) {
            return true;
        }

        return false;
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
    }

    public static boolean isAggroLeader(Player player, Mob mob) {
        return mob.getData(ModData.MOB_DATA).queryTargets().get(player).isAggroLeader();
    }

    public static boolean hasTargets(Mob mob) {
        return !mob.getData(ModData.MOB_DATA).queryTargets().isEmpty();
    }

}
