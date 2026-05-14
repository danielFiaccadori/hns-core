package net.dndats.hackersandslashers.common.setup;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.goals.InvestigateSuspiciousActionGoal;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.goals.LookForTarget;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class ModMobAssetInjector {

    public static boolean isBrainDriven(Mob mob) {
        return mob.getBrain().checkMemory(MemoryModuleType.WALK_TARGET, MemoryStatus.REGISTERED)
                || mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED);
    }

    public static void sanitizeBrainMob(Mob mob) {
        var goalsToRemove = mob.goalSelector.getAvailableGoals().stream()
                .map(WrappedGoal::getGoal)
                .filter(goal -> goal instanceof InvestigateSuspiciousActionGoal || goal instanceof LookForTarget)
                .toList();

        for (Goal goal : goalsToRemove) {
            mob.goalSelector.removeGoal(goal);
        }
    }

    // Adds custom AI behavior to mobs
    @SubscribeEvent
    public static void modifyMobAI(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof Mob mob && mob instanceof Enemy) {

            if (isBrainDriven(mob)) {
                sanitizeBrainMob(mob);
                return;
            }

            if (mob.goalSelector.getAvailableGoals().stream().noneMatch(wrapped -> wrapped.getGoal() instanceof InvestigateSuspiciousActionGoal)) {
                mob.goalSelector.addGoal(4, new InvestigateSuspiciousActionGoal(mob));
            }
            if (mob.goalSelector.getAvailableGoals().stream().noneMatch(wrapped -> wrapped.getGoal() instanceof LookForTarget)) {
                mob.goalSelector.addGoal(8, new LookForTarget(mob));
            }
        }
    }

}
