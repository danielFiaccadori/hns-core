package net.dndats.hackersandslashers.events;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.combat.mechanics.stealth.Stealth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class StealthHandler {

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void handleStealthBehavior(LivingChangeTargetEvent event) {
        try {
            if (HackersAndSlashers.serverConfig.enable_stealth_system) {
                Stealth.stealthBehavior(event);
            }
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to cancel entity target: {}", e.getMessage());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void handleStealthBehaviorPassive(EntityTickEvent.Pre event) {
        try {
            if (HackersAndSlashers.serverConfig.enable_stealth_system) {
                Stealth.stealthBehaviorPassive(event);
            }
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to cancel entity target(passive mob): {}", e.getMessage());
        }
    }

    @SubscribeEvent
    public static void handleMobSoundListenEntityBehavior(PlayLevelSoundEvent.AtEntity event) {
        try {
            if (HackersAndSlashers.serverConfig.enable_stealth_system) {
                Stealth.mobSoundListeningEntity(event);
            }
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to alert listener mobs(entity): {}", e.getMessage());
        }
    }

    @SubscribeEvent
    public static void handleMobSoundListenLevelBehavior(PlayLevelSoundEvent.AtPosition event) {
        try {
            if (HackersAndSlashers.serverConfig.enable_stealth_system) {
                Stealth.mobSoundListeningAmbient(event);
            }
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to alert listener mobs(ambient): {}", e.getMessage());
        }
    }

    @SubscribeEvent
    public static void handleProjectileImpactBehavior(ProjectileImpactEvent event) {
        try {
            if (HackersAndSlashers.serverConfig.enable_stealth_system) {
                Stealth.projectileImpactBehavior(event);
            }
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to alert a mob from a projectile impact: {}", e.getMessage());
        }
    }

    @SubscribeEvent
    public static void handleOnHitBehavior(LivingIncomingDamageEvent event) {
        try {
            if (HackersAndSlashers.serverConfig.enable_stealth_system) {
                Stealth.onHitBehavior(event);
            }
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to increase alert level on hit: {}", e.getMessage());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void handleMobAlert(EntityTickEvent.Pre event) {
        try {
            if (HackersAndSlashers.serverConfig.enable_stealth_system) {
                Stealth.mobAlert(event);
            }
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to reset entity data (IS_ALERT): {}", e.getMessage());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void resetScheduledTracker(PlayerEvent.PlayerLoggedInEvent event) {
        scheduledTracker = 0;
    }

    private static int scheduledTracker = 0;

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void mobTargetTracker(PlayerTickEvent.Pre event) {
        try {
            if (!event.getEntity().level().isClientSide && HackersAndSlashers.serverConfig.enable_stealth_system) {
                scheduledTracker++;
                if (scheduledTracker >= 5) {
                    scheduledTracker = 0;
                    for (Player player : event.getEntity().level().players()) {
                        Stealth.updatePlayerVisibility(player);
                    }
                }
            }
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Error while trying to change player data: {}", e.getMessage());
        }
    }

}
