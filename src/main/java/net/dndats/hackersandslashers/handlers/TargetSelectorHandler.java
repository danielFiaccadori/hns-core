package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.targeting.TargetSelectorManager;
import net.dndats.hackersandslashers.compat.events.HealingDoneEvent;
import net.dndats.api.events.PlayerBashEvent;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Objects;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class TargetSelectorHandler {

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void handleTargetSelectorBehavior(EntityTickEvent.Post event) {
        try {
            TargetSelectorManager.targetSelectorBehavior(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void generateHealingThreat(HealingDoneEvent event) {
        try {
            TargetSelectorManager.onHealingDoneAggroStats(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void generateDamageThreat(LivingIncomingDamageEvent event) {
        try {
            TargetSelectorManager.updateDamageAggroStats(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void generateDebuffThreat(MobEffectEvent.Added event) {
        try {
            TargetSelectorManager.effectAppliedAggroStats(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void generateArmorMitigationThreat(LivingIncomingDamageEvent event) {
        try {
            TargetSelectorManager.updateAbsorbedDamageAggroStats(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void generateBlockingThreat(LivingShieldBlockEvent event) {
        try {
            TargetSelectorManager.updateBlockAggroStats(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void generateBashThreat(PlayerBashEvent event) {
        try {
            TargetSelectorManager.updateBashAggroStats(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

}
