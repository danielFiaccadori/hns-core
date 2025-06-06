package net.dndats.hackersandslashers.impl.combat.mechanics.ai;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.goals.IdleLookAroundGoal;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.goals.PatrolGoal;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class MobAIInjector {

    @SubscribeEvent
    public static void modifyMobAI(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof Mob mob && mob instanceof Enemy) {
            if (mob.goalSelector.getAvailableGoals().stream().noneMatch(goal -> goal.getGoal() instanceof PatrolGoal)) {
                mob.goalSelector.addGoal(10, new PatrolGoal(mob));
            }
            if (mob.goalSelector.getAvailableGoals().stream().noneMatch(goal -> goal.getGoal() instanceof IdleLookAroundGoal)) {
                mob.goalSelector.addGoal(3, new IdleLookAroundGoal(mob));
            }
        }
    }

}
