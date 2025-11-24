package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.SweepAttackEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class ComboHandler {

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void cancelVanillaSweep(SweepAttackEvent event) {
        try {
            return;
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

}
