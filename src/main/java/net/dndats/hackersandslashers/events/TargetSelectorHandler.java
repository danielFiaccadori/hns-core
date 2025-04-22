package net.dndats.hackersandslashers.events;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.combat.mechanics.targeting.TargetSelector;
import net.dndats.hackersandslashers.api.events.HealingDoneEvent;
import net.dndats.hackersandslashers.api.events.PlayerBashEvent;
import net.dndats.hackersandslashers.api.events.PlayerParryEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class TargetSelectorHandler {

    @SubscribeEvent
    public static void handleDistributeExpOnMobDeath(LivingDeathEvent event) {
        try {
            TargetSelector.distributeRewardsOnMobDeath(event);
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to distribute exp for players: {}", e.getMessage());
        }
    }

    @SubscribeEvent
    public static void generateHealingThreat(HealingDoneEvent event) {
        try {
            TargetSelector.onHealingDoneAggroStats(event);
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to generate threat from healing done: {}", e.getMessage());
        }
    }

    @SubscribeEvent
    public static void handleTargetSelectorBehavior(EntityTickEvent.Pre event) {
        try {
            TargetSelector.targetSelectorBehavior(event);
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to set target: {}", e.getMessage());
        }
    }

    @SubscribeEvent
    public static void generateDamageThreat(LivingIncomingDamageEvent event) {
        try {
            TargetSelector.updateDamageAggroStats(event);
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to generate threat from damage: {}", e.getMessage());
        }
    }

    @SubscribeEvent
    public static void generateDebuffThreat(MobEffectEvent.Added event) {
        try {
            TargetSelector.effectAppliedAggroStats(event);
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to generate threat from debuff: {}", e.getMessage());
        }
    }

    @SubscribeEvent
    public static void generateArmorMitigationThreat(LivingIncomingDamageEvent event) {
        try {
            TargetSelector.updateReducedDamageAggroStats(event);
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to generate threat from armor reduction: {}", e.getMessage());
        }
    }

    @SubscribeEvent
    public static void generatePlayerInteractionThreat(PlayerInteractEvent.EntityInteractSpecific event) {
        try {
            TargetSelector.updatePlayerInteractionAggroStats(event);
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to generate threat from player interaction: {}", e.getMessage());
        }
    }

    @SubscribeEvent
    public static void generateBlockingThreat(LivingShieldBlockEvent event) {
        try {
            TargetSelector.updateBlockAggroStats(event);
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to generate threat from blocking: {}", e.getMessage());
        }
    }

    @SubscribeEvent
    public static void generateBashThreat(PlayerBashEvent event) {
        try {
            TargetSelector.updateBashAggroStats(event);
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to generate threat from bash: {}", e.getMessage());
        }
    }

    @SubscribeEvent
    public static void generateParryThreat(PlayerParryEvent event) {
        try {
            TargetSelector.updateParryAggroStats(event);
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to generate threat from parry: {}", e.getMessage());
        }
    }

}
