package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.combat.mechanics.targeting.CombatStats;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;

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

    public static void stopTargeting(Mob mob, Player player) {
        if (mob instanceof Warden warden) {
            warden.getAngerManagement().clearAnger(player);
        }

        if (mob instanceof NeutralMob neutralMob) {
            neutralMob.stopBeingAngry();
        }

        TargetSelectorHelper.removeTarget(player, mob);
    }

    public static void changeTargetTo(Mob mob, LivingEntity newTarget) {
        if (mob instanceof NeutralMob neutralMob) {
            neutralMob.forgetCurrentTargetAndRefreshUniversalAnger();
            neutralMob.setPersistentAngerTarget(newTarget.getUUID());
        }

        mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        mob.getBrain().eraseMemory(MemoryModuleType.ANGRY_AT);
        mob.getBrain().eraseMemory(MemoryModuleType.LOOK_TARGET);

        mob.setTarget(newTarget);

        mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, newTarget);
        mob.getBrain().setMemory(MemoryModuleType.ANGRY_AT, newTarget.getUUID());
    }

    public static void addTarget(LivingEntity player, Mob mob) {
        mob.getData(ModDataAttachments.MOB_DATA).addTarget(player);
    }

    public static void removeTarget(LivingEntity entity, Mob mob) {
        mob.getData(ModDataAttachments.MOB_DATA).removeTarget(entity);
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
