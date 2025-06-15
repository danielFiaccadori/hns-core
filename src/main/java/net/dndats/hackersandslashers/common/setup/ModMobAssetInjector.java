package net.dndats.hackersandslashers.common.setup;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.goals.LookForTarget;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.goals.SearchTargetGoal;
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
            if (mob.goalSelector.getAvailableGoals().stream().noneMatch(goal -> goal.getGoal() instanceof SearchTargetGoal)) {
                mob.goalSelector.addGoal(10, new SearchTargetGoal(mob));
            }
            if (mob.goalSelector.getAvailableGoals().stream().noneMatch(goal -> goal.getGoal() instanceof LookForTarget)) {
                mob.goalSelector.addGoal(3, new LookForTarget(mob));
            }
        }
    }

}
