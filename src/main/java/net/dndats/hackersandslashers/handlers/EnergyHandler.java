package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class EnergyHandler {

    @SubscribeEvent
    public static void handleEnergyRestoration(ClientTickEvent.Pre event) {
        try {
            EnergyManager.restoreEnergy(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

}
