package net.dndats.hackersandslashers.common.setup;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.goals.LookForTarget;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.goals.InvestigateSuspiciousActionGoal;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class ModMobAssetInjector {

    // Adds custom AI behavior to mobs
    @SubscribeEvent
    public static void modifyMobAI(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof Mob mob && mob instanceof Enemy) {
            if (mob.goalSelector.getAvailableGoals().stream().noneMatch(goal -> goal.getGoal() instanceof InvestigateSuspiciousActionGoal)) {
                mob.goalSelector.addGoal(4, new InvestigateSuspiciousActionGoal(mob));
            }
            if (mob.goalSelector.getAvailableGoals().stream().noneMatch(goal -> goal.getGoal() instanceof LookForTarget)) {
                mob.goalSelector.addGoal(8, new LookForTarget(mob));
            }
        }
    }

}
