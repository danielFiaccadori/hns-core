package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.balancement.BalancementManager;
import net.dndats.hackersandslashers.impl.manager.TemporaryAttributeManager;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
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

    @SubscribeEvent
    public static void handleLivingEntityTemporaryAttributes(EntityTickEvent.Post event) {
        try {
            if (!(event.getEntity() instanceof Player)
                    && event.getEntity() instanceof LivingEntity living
                    && TemporaryAttributeManager.hasActiveModifiers(living)) {
                TemporaryAttributeManager.tick(living);
            }
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

}
