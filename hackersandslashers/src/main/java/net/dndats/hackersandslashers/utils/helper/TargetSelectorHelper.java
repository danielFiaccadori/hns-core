package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.common.network.packets.S2C_PacketUpdateClientTargetData;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.AlertState;
import net.dndats.hackersandslashers.impl.combat.mechanics.targeting.CombatStats;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.entity.ai.memory.MemoryStatus;

public class TargetSelectorHelper {

    public static boolean canTarget(Mob mob, LivingEntity other) {
        if (mob == null || other == null || !mob.isAlive() || !other.isAlive()) return false;

        if (other instanceof Player player) {
            if (player.isSpectator() || player.isCreative()) {
                return false;
            }
        }

        if (!mob.canAttack(other)) return false;

        TargetingConditions conditions = TargetingConditions.forCombat();
        return conditions.test(mob, other);
    }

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
        TargetSelectorHelper.removeTarget(player, mob);
        if (TargetSelectorHelper.getTargets(mob).isEmpty()) EntityHelper.setAlertState(mob, AlertState.IDLING);

        // TODO: verify this works against brain-based AI mobs
        if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) {
            Optional<LivingEntity> currentBrainTarget = mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET);

            if (currentBrainTarget.isPresent() && currentBrainTarget.get() == player) {
                mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
                mob.getBrain().eraseMemory(MemoryModuleType.ANGRY_AT);
            }
        }
    }

    public static void changeTargetTo(Mob mob, LivingEntity newTarget) {
        mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        mob.getBrain().eraseMemory(MemoryModuleType.ANGRY_AT);
        mob.getBrain().eraseMemory(MemoryModuleType.LOOK_TARGET);

        mob.setTarget(newTarget);

        mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, newTarget);
        mob.getBrain().setMemory(MemoryModuleType.ANGRY_AT, newTarget.getUUID());
    }

    public static void addTarget(LivingEntity player, Mob mob) {
        mob.getData(ModDataAttachments.MOB_DATA).addTarget(player);
        if (TargetSelectorHelper.getTargets(mob).isEmpty()) EntityHelper.setAlertState(mob, AlertState.COMBAT);

        syncTargetsToClients(mob);
    }

    public static void removeTarget(LivingEntity entity, Mob mob) {
        mob.getData(ModDataAttachments.MOB_DATA).removeTarget(entity);

        syncTargetsToClients(mob);
    }

    public static CombatStats getTarget(LivingEntity player, Mob mob) {
        return mob.getData(ModDataAttachments.MOB_DATA).queryTargets().get(player);
    }

    public static boolean containsTarget(LivingEntity player, Mob mob) {
        return mob.getData(ModDataAttachments.MOB_DATA).queryTargets().containsKey(player);
    }

    public static void clearTargets(Mob mob) {
        mob.getData(ModDataAttachments.MOB_DATA).clearTargets();

        syncTargetsToClients(mob);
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
        CombatStats stats = getTarget(player, mob);
        return stats != null && stats.isAggroLeader();
    }

    public static boolean hasTargets(Mob mob) {
        return !mob.getData(ModDataAttachments.MOB_DATA).queryTargets().isEmpty();
    }

    public static void syncTargetsToClients(Mob mob) {
        if (mob.level().isClientSide()) return;

        List<Integer> targetIds = getTargets(mob).keySet().stream()
                .map(LivingEntity::getId)
                .toList();

        PacketDistributor.sendToPlayersTrackingEntity(mob, new S2C_PacketUpdateClientTargetData(mob.getId(), targetIds));
    }

}
