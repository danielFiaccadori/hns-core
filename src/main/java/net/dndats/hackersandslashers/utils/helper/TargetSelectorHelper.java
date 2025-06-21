package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.combat.mechanics.targeting.CombatStats;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;

import java.util.HashMap;

public class TargetSelectorHelper {

    public static boolean isFriendly(Mob mob, LivingEntity other) {
        if (mob == null || other == null) {
            return false;
        }

        if (mob instanceof TamableAnimal tamableAnimal) {
            if (tamableAnimal.isOwnedBy(other)) {
                return true;
            }
        }

        if (mob.isAlliedTo(other)) {
            return true;
        }

        return false;
    }

    public static void addTarget(LivingEntity player, Mob mob) {
        mob.getData(ModDataAttachments.MOB_DATA).addTarget(player);
    }

    public static CombatStats getTarget(LivingEntity player, Mob mob) {
        return mob.getData(ModDataAttachments.MOB_DATA).queryTargets().get(player);
    }

    public static boolean containsTarget(LivingEntity player, Mob mob) {
        return mob.getData(ModDataAttachments.MOB_DATA).queryTargets().containsKey(player);
    }

    public static void clearTargets(Mob mob) {
        mob.getData(ModDataAttachments.MOB_DATA).clearTargets();
    }

    public static HashMap<LivingEntity, CombatStats> getTargets(Mob mob) {
        return mob.getData(ModDataAttachments.MOB_DATA).queryTargets();
    }

    public static boolean hasAggroLeader(Mob mob) {
        return mob.getData(ModDataAttachments.MOB_DATA).queryTargets().entrySet().stream().anyMatch(playerCombatStatsEntry ->
                playerCombatStatsEntry.getValue().isAggroLeader());
    }

    public static void setAggroLeader(LivingEntity player, Mob mob, boolean is) {
        mob.getData(ModDataAttachments.MOB_DATA).queryTargets().get(player).setAggroLeader(is);
    }

    public static boolean isAggroLeader(LivingEntity player, Mob mob) {
        return mob.getData(ModDataAttachments.MOB_DATA).queryTargets().get(player).isAggroLeader();
    }

    public static boolean hasTargets(Mob mob) {
        return !mob.getData(ModDataAttachments.MOB_DATA).queryTargets().isEmpty();
    }

}
