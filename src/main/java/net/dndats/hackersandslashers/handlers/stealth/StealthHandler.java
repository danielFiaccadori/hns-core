package net.dndats.hackersandslashers.handlers.stealth;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.stealth.StealthExtras;
import net.dndats.hackersandslashers.impl.combat.mechanics.stealth.StealthManager;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.DatapackHelper;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class StealthHandler {

    @SubscribeEvent
    public static void handleMobPatience(EntityTickEvent.Pre event) {
        try {
            if (event.getEntity() instanceof Mob mob) {
                EntityHelper.increasePatience(mob, 0.1);
            }
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void handleStealthBehavior(LivingChangeTargetEvent event) {
        try {
            if (HackersAndSlashers.serverConfig.enable_stealth_system) {
                StealthManager.stealthBehaviorByTargeting(event);
            }
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    private static int scheduledMobTick = 0;

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void handleStealthBehaviorVision(EntityTickEvent.Pre event) {
        try {
            scheduledMobTick++;
            if (scheduledMobTick >= 5) {
                scheduledMobTick = 0;
                if (HackersAndSlashers.serverConfig.enable_stealth_system) {
                    if (event.getEntity() instanceof Mob mob) {
                        if (DatapackHelper.hasMobTrueVision(mob)) {
                            StealthManager.trueVision(event);
                        } else {
                            StealthManager.mobVisualPerception(event);
                        }
                    }
                }
            }
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void handleStealthExtras(EntityTickEvent.Pre event) {
        try {
            if (HackersAndSlashers.serverConfig.enable_stealth_system) {
                StealthExtras.wakeUpSleepingMob(event);
            }
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void handleMobSoundListenLevelBehavior(PlayLevelSoundEvent.AtPosition event) {
        try {
            if (HackersAndSlashers.serverConfig.enable_stealth_system) {
                StealthManager.mobListenActions(event);
            }
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void handleMobSoundListenEntityBehavior(PlayLevelSoundEvent.AtPosition event) {
        try {
            if (HackersAndSlashers.serverConfig.enable_stealth_system) {
                StealthManager.mobListenMovement(event);
            }
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void handleCalculateMobVisionPenalties(EntityTickEvent.Post event) {
        try {
            if (HackersAndSlashers.serverConfig.enable_stealth_system) {
                StealthManager.calculateMobPenalties(event);
            }
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void handleProjectileImpactBehavior(ProjectileImpactEvent event) {
        try {
            if (HackersAndSlashers.serverConfig.enable_stealth_system) {
                StealthManager.projectileImpactBehavior(event);
            }
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void handleOnHitBehavior(LivingIncomingDamageEvent event) {
        try {
            if (HackersAndSlashers.serverConfig.enable_stealth_system) {
                StealthManager.onHitBehavior(event);
            }
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void handleMobAlert(EntityTickEvent.Post event) {
        try {
            if (HackersAndSlashers.serverConfig.enable_stealth_system) {
                StealthManager.decayMobAlert(event);
            }
        } catch (Exception e) {
            FancyLogger.log(e);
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
                        StealthManager.updatePlayerVisibility(player);
                    }
                }
            }
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

}
