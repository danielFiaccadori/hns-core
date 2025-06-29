package net.dndats.hackersandslashers.impl.combat.mechanics.stealth;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.MobData;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.utils.helper.*;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.*;

public class Stealth {

    /**
     * This method represents the stealth mechanic behavior.
     *
     * @param event: the event responsible by changing the behavior of aware mobs
     */

    public static void stealthBehaviorByTargeting(LivingChangeTargetEvent event) {
        if (((event.getEntity() instanceof Mob mob) && event.getNewAboutToBeSetTarget() instanceof Player player)) {
            double alertLevel = EntityHelper.getSightLevel(player, mob);

            if (alertLevel >= 60) EntityHelper.addMobPotentialTarget(mob, player);
            if (alertLevel >= 90) {
                TargetSelectorHelper.addTarget(player, mob);
            }
        }
    }

    public static void mobPerception(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof Mob mob && !mob.level().isClientSide()) {
            AABB broadSearchArea = mob.getBoundingBox().inflate(MAX_DETECTION_RANGE);
            List<Player> nearbyPlayers = mob.level().getEntitiesOfClass(Player.class, broadSearchArea);

            for (Player player : nearbyPlayers) {
                if (StealthHelper.isOnViewRange(mob, player)) {
                    double oldAlertLevel = EntityHelper.getSightLevel(player, mob);

                    double alertPoints = DatapackHelper.hasMobTrueVision(mob) ? 100 : calculateAlertPoints(player, mob);
                    double newAlertLevel = Math.clamp(oldAlertLevel + alertPoints, 0, 100);

                    EntityHelper.setSightLevel(player, mob, newAlertLevel);

                    if (oldAlertLevel < 100 && newAlertLevel >= 100) {
                        spreadLocalSightLevel(mob, player);
                    }
                }
            }
        }
    }

    public static void spreadLocalSightLevel(Mob alerter, Player target) {
        if (DatapackHelper.hasMobCollectivePerception(alerter)) {
            AABB alertArea = alerter.getBoundingBox().inflate(MAX_DETECTION_RANGE);

            alerter.level().getEntitiesOfClass(alerter.getClass(), alertArea)
                    .forEach(ally -> {
                        if (ally == alerter) return;
                        double maxDetectionForMob = Math.max(DatapackHelper.getMobListeningRange(ally), DatapackHelper.getMobVisionRange(ally));

                        if (ally.distanceToSqr(alerter) <= maxDetectionForMob * maxDetectionForMob) {

                            if (DatapackHelper.hasMobCollectivePerception(ally)) {
                                EntityHelper.setSightLevel(target, ally, 100);
                            } else {
                                if (EntityHelper.getSightLevel(target, ally) < 60) {
                                    EntityHelper.setSightLevel(target, ally, 60);
                                }
                            }
                            EntityHelper.addMobPotentialTarget(ally, target);
                        }
                    });

        }
    }

    private static final Integer MAX_DETECTION_RANGE = 64;

    /**
     * This method calculates the probability of the player being targeted based on its environment.
     * The amount is calculated by points, where the default base score is of 10.
     *
     * @param player : the player in context
     * @param mob:   the mob in context
     * @return the amount of points, or "visibility" of the player to the mob in context
     */

    private static double calculateAlertPoints(Player player, Mob mob) {
        double points = 0;

        points -= StealthHelper.getSneakiness(player);
        points -= player.isInvisible() && HackersAndSlashers.serverConfig.invisibility_impact_stealthiness ? 80 : 0;
        points += StealthHelper.isOnPersonalSpace(player, mob) ? 100 : 0;

        if (StealthHelper.isOnFov(mob, player)) {
            points += TargetSelectorHelper.containsTarget(player, mob) || EntityHelper.isInCombatWithPlayer(player, mob) ? 100 : 0;
            points += StealthHelper.getDynamicSightWeight(player, mob);
            points += StealthHelper.getDynamicLightWeight(player, mob);
        }

        return Math.min(points, 100);
    }

    /**
     * This is a method that changes the visibility level data attachment of the player
     * The data attachment is purely used for a visual feedback of the detection overlay, although it needs a server side behavior too
     *
     * @param player: the player in context
     */

    public static void updatePlayerVisibility(Player player) {
        if (player == null) return;

        Optional<Mob> mostAlertMob = player.level()
                .getEntitiesOfClass(Mob.class, new AABB(player.position(), player.position()).inflate(MAX_DETECTION_RANGE))
                .stream()
                .max(Comparator.comparingDouble(mob -> EntityHelper.getSightLevel(player, mob)));

        double visibility = mostAlertMob.map(mob -> EntityHelper.getSightLevel(player, mob)).orElse(0.0);
        PlayerHelper.updateVisibilityLevel(player, visibility);
    }

    /**
     * This method manages the continuity of alert level to aggressive mobs
     *
     * @param event: the event responsible by managing the alert state
     */

    public static void decayMobAlert(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof Mob mob && !mob.level().isClientSide()) {
            MobData data = mob.getData(ModDataAttachments.MOB_DATA);
            Map<UUID, Double> alerts = data.getSightedPlayers();

            if (alerts.isEmpty()) return;

            for (UUID playerId : new HashSet<>(alerts.keySet())) {
                Player player = mob.level().getPlayerByUUID(playerId);
                Double currentAlert = alerts.get(playerId);

                if (player == null || currentAlert == null) {
                    alerts.remove(playerId);
                    continue;
                }

                double maxBounds = Math.max(DatapackHelper.getMobVisionRange(mob), DatapackHelper.getMobListeningRange(mob));
                if (player.distanceToSqr(mob) > maxBounds * maxBounds) {
                    alerts.remove(playerId);
                    continue;
                }

                boolean isAlertSensible = EntityHelper.getIsSearching(mob) || EntityHelper.getIsPatrolling(mob);
                if (isAlertSensible && currentAlert <= 40) {
                    data.setAlertForPlayer(player, 40.0);
                    continue;
                }

                double decayRate;

                if (currentAlert >= 90) {
                    decayRate = 0.5;
                } else if (currentAlert >= 40) {
                    decayRate = 1.0;
                } else {
                    decayRate = 2.0;
                }

                double newAlert = currentAlert - decayRate;

                if (newAlert <= 0) {
                    alerts.remove(playerId);
                } else {
                    data.setAlertForPlayer(player, newAlert);
                }
            }
        }
    }

    /**
     * Those methods manage multiple behaviors related to stealth
     */

    public static void onHitBehavior(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof Player player && event.getEntity() instanceof Mob mob) {
            if (mob instanceof AgeableMob) return;

            double damage = event.getAmount(); // Damage from the attack
            double health = mob.getHealth();  // Mob's current health before hit
            boolean isInstakill = damage >= health; // Check if the attack is lethal in one hit

            // Check if the mob was seen before deciding alert propagation
            boolean wasSeen = wasMobSeen(mob, player);

            if (EntityHelper.getSightLevel(player, mob) < 100 && !(event.getAmount() >= mob.getHealth())) {
                EntityHelper.setSightLevel(player, mob, 100);
                EntityHelper.addMobPotentialTarget(mob, player);

                if (HackersAndSlashers.serverConfig.should_mobs_alert_others) {
                    {
                        // If it was an unseen instakill, don't propagate alert
                        if (isInstakill && !wasSeen && PlayerHelper.getVisibilityLevel(player) < 10) {
                            return;
                        }

                        AABB alertArea = mob.getBoundingBox().inflate(MAX_DETECTION_RANGE);

                        mob.level().getEntitiesOfClass(mob.getClass(), alertArea)
                                .forEach(ally -> {
                                    if (ally == mob) return;

                                    double allyHearingRange = DatapackHelper.getMobListeningRange(mob);

                                    if ((ally.distanceToSqr(mob) <= allyHearingRange * allyHearingRange && ally.hasLineOfSight(player))
                                            || DatapackHelper.hasMobCollectivePerception(mob)) {
                                        EntityHelper.addMobPotentialTarget(ally, player);
                                        EntityHelper.setSightLevel(player, ally, 100);
                                    }
                                });

                    }
                }
            }
        }
    }

    private static boolean wasMobSeen(Mob victim, Player attacker) {
        AABB broadSearchArea = victim.getBoundingBox().inflate(MAX_DETECTION_RANGE);
        List<Mob> potentialWitnesses = victim.level().getEntitiesOfClass(Mob.class, broadSearchArea);

        // Ignore the victim itself
        // Check if the observer has line-of-sight to the victim
        // Someone saw the kill!
        return potentialWitnesses.stream()
                .filter(observer -> observer != victim)
                .anyMatch(observer -> {
                    double mobVisionRange = DatapackHelper.getMobVisionRange(observer);

                    return observer.distanceToSqr(victim) <= mobVisionRange * mobVisionRange &&
                            observer.hasLineOfSight(victim) &&
                            StealthHelper.isOnFov(observer, attacker);
                });
    }

    public static void mobListenMovement(PlayLevelSoundEvent.AtPosition event) {
        if (event.getLevel().isClientSide() || event.getSound() == null) {
            return;
        }

        if (event.getSound().toString().contains("step")) {

            List<Player> playersNearSound = event.getLevel().getEntitiesOfClass(Player.class,
                    new AABB(event.getPosition(), event.getPosition()).inflate(2.0));
            if (playersNearSound.isEmpty()) {
                return;
            }
            Player player = playersNearSound.getFirst();

            float heardVolume = event.getOriginalVolume();

            if (heardVolume <= 0.0f) {
                return;
            }

            AABB broadSearchArea = new AABB(player.blockPosition()).inflate(MAX_DETECTION_RANGE);
            List<Mob> nearbyMobs = player.level().getEntitiesOfClass(Mob.class, broadSearchArea);

            for (Mob mob : nearbyMobs) {
                double mobHearingRange = DatapackHelper.getMobListeningRange(mob);
                double distanceToPlayer = EntityHelper.getDistanceBetweenEntities(player, mob);

                if (distanceToPlayer <= mobHearingRange) {
                    double alertPoints = heardVolume * 100;

                    alertPoints *= DatapackHelper.getMobAuditiveAccuracy(mob);

                    alertPoints -= distanceToPlayer;

                    if (alertPoints > 0) {
                        EntityHelper.setSightLevel(player, mob, EntityHelper.getSightLevel(player,mob) + alertPoints);
                    }
                }
            }
        }
    }

    public static void mobListenActions(PlayLevelSoundEvent.AtPosition event) {
        if (!HackersAndSlashers.serverConfig.should_mobs_listen_player) return;
        if (event.getLevel().isClientSide()) return;
        if (event.getSource() != SoundSource.PLAYERS && event.getSource() != SoundSource.BLOCKS) return;
        if (event.getSound() == null) return;

        SoundEvent sound = event.getSound().value();
        if (HackersAndSlashers.serverConfig.isSoundAllowed(sound)) {

            double maxSearchRange = MAX_DETECTION_RANGE;
            AABB broadSearchArea = new AABB(event.getPosition(), event.getPosition()).inflate(maxSearchRange);
            List<Mob> nearbyMobs = event.getLevel().getEntitiesOfClass(Mob.class, broadSearchArea);

            List<Player> playersNearSound = event.getLevel().getEntitiesOfClass(Player.class, new AABB(event.getPosition(), event.getPosition()).inflate(5));
            if (playersNearSound.isEmpty()) return;
            Player closestPlayer = playersNearSound.getFirst();

            for (Mob mob : nearbyMobs) {
                double mobHearingRange = DatapackHelper.getMobListeningRange(mob);

                if (mob.position().distanceToSqr(event.getPosition()) <= mobHearingRange * mobHearingRange) {
                    if (mob instanceof Monster monster) {
                        EntityHelper.addMobPotentialTarget(monster, closestPlayer);
                    }
                }
            }
        }
    }

    public static void projectileImpactBehavior(ProjectileImpactEvent event) {
        if (!HackersAndSlashers.serverConfig.should_mobs_listen_player) {
            return;
        }

        Entity projectile = event.getProjectile();

        if (event.getProjectile().getOwner() instanceof Player player) {

            AABB broadSearchArea = projectile.getBoundingBox().inflate(MAX_DETECTION_RANGE);
            List<Mob> nearbyMobs = projectile.level().getEntitiesOfClass(Mob.class, broadSearchArea);

            for (Mob mob : nearbyMobs) {
                double mobHearingRange = DatapackHelper.getMobListeningRange(mob);

                if (mob.position().distanceToSqr(projectile.position()) <= mobHearingRange * mobHearingRange &&
                        mob.hasLineOfSight(projectile) &&
                        !event.getRayTraceResult().getType().equals(HitResult.Type.ENTITY)) {

                    if (mob instanceof Monster monster) {
                        if (StealthHelper.isOnFov(mob, player)) {
                            EntityHelper.addMobPotentialTarget(monster, player);
                        } else {
                            EntityHelper.addMobPotentialTarget(monster, projectile);
                        }
                    }
                }
            }

        }
    }

    public static void calculateMobPenalties(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof Mob mob) {
            double totalVisionPenalties = StealthHelper.calculateVisionRangePenalties(mob);
            double totalListeningPenalties = StealthHelper.calculateListeningRangePenalties(mob);

            mob.getData(ModDataAttachments.MOB_DATA).setVisionRangePenalty(totalVisionPenalties);
            mob.getData(ModDataAttachments.MOB_DATA).setListeningRangePenalty(totalListeningPenalties);
            mob.getData(ModDataAttachments.MOB_DATA).setListeningRangePenalty(totalListeningPenalties);
        }
    }

}