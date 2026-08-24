package net.dndats.hackersandslashers.handlers.movement;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.mounted.MountedCombatManager;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.dndats.hackersandslashers.utils.FancyLogger;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class MountedCombatHandler {

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        try {
            MountedCombatManager.tickMountSpeed(event.getEntity());
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void onMountStatusChange(EntityMountEvent event) {
        try {
            MountedCombatManager.onDismount(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }
}
