package net.dndats.hackersandslashers.api.combat.mechanics.ai;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.combat.mechanics.ai.goals.AvoidCombatGoal;
import net.dndats.hackersandslashers.api.combat.mechanics.ai.goals.LookAtVisiblePlayerGoal;
import net.dndats.hackersandslashers.api.combat.mechanics.ai.goals.PatrolGoal;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.ArrayList;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class MobAIInjector {

    @SubscribeEvent
    public static void modifyMobAI(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof Monster mob) {
            for (WrappedGoal wrappedGoal : new ArrayList<>(mob.goalSelector.getAvailableGoals())) {
                if (wrappedGoal.getGoal() instanceof LookAtPlayerGoal) {
                    mob.goalSelector.removeGoal(wrappedGoal.getGoal());
                }
            }

            mob.goalSelector.addGoal(100, new LookAtVisiblePlayerGoal(mob, Player.class, 20));
            mob.goalSelector.addGoal(100, new PatrolGoal(mob));
        }
//        if (event.getEntity() instanceof AgeableMob mob) {
//            mob.goalSelector.addGoal(100, new AvoidCombatGoal(mob, 1.5));
//        }
    }

}
