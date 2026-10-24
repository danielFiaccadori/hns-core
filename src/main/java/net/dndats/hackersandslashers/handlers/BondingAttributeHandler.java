package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.manager.BondingManager;
import net.dndats.hackersandslashers.impl.manager.WeaponAttributeManager;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class BondingAttributeHandler {

    @SubscribeEvent
    public static void onWeaponAttributes(ItemAttributeModifierEvent event) {
        WeaponAttributeManager.applyPresetAttributes(event);
        BondingManager.applyProgressionScaling(event);
    }
}
