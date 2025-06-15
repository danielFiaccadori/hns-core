package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.targeting.TargetSelector;
import net.dndats.hackersandslashers.compat.events.HealingDoneEvent;
import net.dndats.api.events.PlayerBashEvent;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class TargetSelectorHandler {

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void handleTargetSelectorBehavior(EntityTickEvent.Post event) {
        try {
            TargetSelector.targetSelectorBehavior(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void generateHealingThreat(HealingDoneEvent event) {
        try {
            TargetSelector.onHealingDoneAggroStats(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void generateDamageThreat(LivingIncomingDamageEvent event) {
        try {
            TargetSelector.updateDamageAggroStats(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void generateDebuffThreat(MobEffectEvent.Added event) {
        try {
            TargetSelector.effectAppliedAggroStats(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void generateArmorMitigationThreat(LivingIncomingDamageEvent event) {
        try {
            TargetSelector.updateAbsorbedDamageAggroStats(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void generateBlockingThreat(LivingShieldBlockEvent event) {
        try {
            TargetSelector.updateBlockAggroStats(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void generateBashThreat(PlayerBashEvent event) {
        try {
            TargetSelector.updateBashAggroStats(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

}
