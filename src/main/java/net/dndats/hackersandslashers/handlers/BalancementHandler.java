package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.balancement.BalancementManager;
import net.dndats.hackersandslashers.impl.manager.TemporaryAttributeManager;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class BalancementHandler {

    @SubscribeEvent
    public static void handleArmorReduceMovespeed(PlayerTickEvent.Pre event) {
        try {
            BalancementManager.armorReduceMovespeed(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void handleTemporaryAttributes(PlayerTickEvent.Post event) {
        try {
            TemporaryAttributeManager.tick(event.getEntity());
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

}
