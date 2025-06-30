package net.dndats.hackersandslashers.handlers;

import net.dndats.api.events.LivingAttackCriticalEvent;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.critical.logic.HeadshotLogic;
import net.dndats.hackersandslashers.impl.combat.critical.logic.RiposteLogic;
import net.dndats.hackersandslashers.impl.combat.critical.logic.SneakyAttackLogic;
import net.dndats.hackersandslashers.impl.manager.DamageManager;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class DamageHandler {

    @SubscribeEvent
    public static void disableCritical(LivingAttackCriticalEvent event) {
        if (event.getCriticalLogic() instanceof SneakyAttackLogic && !HackersAndSlashers.serverConfig.enable_sneaky_attack) {
            event.setCanceled(true);
        }
        if (event.getCriticalLogic() instanceof RiposteLogic && !HackersAndSlashers.serverConfig.enable_riposte) {
            event.setCanceled(true);
        }
        if (event.getCriticalLogic() instanceof HeadshotLogic && !HackersAndSlashers.serverConfig.enable_headshot) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void applyDamageModifiers(LivingIncomingDamageEvent event) {
        try {
            DamageManager.modifyIncomingDamage(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

}
