package net.dndats.hackersandslashers.events;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.combat.mechanics.targeting.TargetSelector;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class TargetSelectorHandler {

    @SubscribeEvent
    public static void handleTargetSelectorBehavior(EntityTickEvent.Pre event) {
        try {
            TargetSelector.targetSelectorBehavior(event);
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to set target: {}", e.getMessage());
        }
    }

    @SubscribeEvent
    public static void updateTargetSelector(LivingIncomingDamageEvent event) {
        try {
            TargetSelector.generateDamageThreat(event);
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to update target selector: {}", e.getMessage());
        }
    }

//    @SubscribeEvent
//    public static void updateTargetSelector(LivingDeathEvent event) {
//        try {
//            TargetSelector.distributeExp(event);
//        } catch (Exception e) {
//            HackersAndSlashers.LOGGER.error("Error while trying to distribute rewards: {}", e.getMessage());
//        }
//    }

}
