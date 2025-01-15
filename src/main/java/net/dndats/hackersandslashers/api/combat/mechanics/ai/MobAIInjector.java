package net.dndats.hackersandslashers.api.combat.mechanics.ai;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.combat.mechanics.ai.goals.MobSearchTargetGoal;
import net.minecraft.world.entity.PathfinderMob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class MobAIInjector {

    @SubscribeEvent
    public static void addMonsterAiGoals(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof PathfinderMob mob) {
            mob.goalSelector.addGoal(100, new MobSearchTargetGoal(mob));
        }
    }

}
