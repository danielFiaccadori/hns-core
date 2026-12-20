package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.manager.SynergyManager;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class SynergyInventoryHandler {

    @SubscribeEvent
    public static void onItemStackedOnOther(ItemStackedOnOtherEvent event) {
        boolean handled = SynergyManager.handleInventoryInteraction(
                event.getPlayer(),
                event.getSlot(),
                event.getClickAction(),
                event.getCarriedItem(),
                event.getCarriedSlotAccess()
        );
        if (handled) {
            event.setCanceled(true);
        }
    }
}
