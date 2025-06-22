package net.dndats.hackersandslashers.impl.combat.mechanics.stealth;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.MobData;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.utils.helper.*;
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

            EntityHelper.setCurrentTargetId(mob, player);

            if (alertLevel == 0) EntityHelper.resetCurrentTargetId(mob);
            if (alertLevel >= 60) EntityHelper.addMobPotentialTarget(mob, player);
            if (alertLevel >= 90) TargetSelectorHelper.addTarget(player, mob);

            if (alertLevel < 90) {
                event.setCanceled(true);

                if (mob.getTarget() == player) {
                    mob.setTarget(null);
                }
            }
        }
    }

    public static void mobPerception(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof Mob mob) {
            if (!HackersAndSlashers.serverConfig.hasTrueVision(mob)) {

                AABB broadSearchArea = mob.getBoundingBox().inflate(MAX_DETECTION_RANGE);
                List<Player> nearbyPlayers = mob.level().getEntitiesOfClass(Player.class, broadSearchArea);

                for (Player player : nearbyPlayers) {
                    double alertPoints = calculateAlertPoints(player, mob);
                    int mobVisionRange = DatapackHelper.getMobVisionRange(mob);

                    if (mob.distanceToSqr(player) <= mobVisionRange * mobVisionRange) {
                        EntityHelper.setSightLevel(player, mob, EntityHelper.getSightLevel(player, mob) + alertPoints);
                    }
                }

            }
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

        if (StealthHelper.isOnFov(mob, player)) {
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
     * Ensures that only mobs tracking this specific player are considered.
     * Prevents multiplayer stealth interference.
     */

    @Deprecated
    private static boolean isMobTrackingPlayer(Mob mob, Player player) {
        MobData data = mob.getData(ModDataAttachments.MOB_DATA);
        return data.getAlertForPlayer(player) > 0 &&
                (!(mob instanceof Monster)
                        || player.isCreative()
                        || !data.getCurrentTarget().isEmpty() && data.getCurrentTarget().equals(player.getUUID().toString())
                        || TargetSelectorHelper.containsTarget(player, mob)
        );
    }

    /**
     * This method manages the continuity of alert level to aggressive mobs
     *
     * @param event: the event responsible by managing the alert state
     */

    public static void decayMobAlert(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof Mob mob) {
            MobData data = mob.getData(ModDataAttachments.MOB_DATA);
            Map<UUID, Double> alerts = data.getSightedPlayers();

            AABB broadSearchArea = mob.getBoundingBox().inflate(MAX_DETECTION_RANGE);
            List<Player> nearbyPlayers = mob.level().getEntitiesOfClass(Player.class, broadSearchArea);

            int visionRange = DatapackHelper.getMobVisionRange(mob);
            int listeningRange = DatapackHelper.getMobListeningRange(mob);

            int maxBounds = Math.max(visionRange, listeningRange);

            if (alerts.isEmpty()) return;

            Iterator<Map.Entry<UUID, Double>> iterator = alerts.entrySet().iterator();

            while (iterator.hasNext()) {
                Map.Entry<UUID, Double> entry = iterator.next();
                double currentAlert = entry.getValue();
                double decayRate = 1.0;
                boolean isOutOfBounds = nearbyPlayers.stream().anyMatch(player -> player.getUUID().equals(entry.getKey()) &&
                        player.distanceToSqr(mob) > maxBounds * maxBounds);

                boolean isAlertSensible = EntityHelper.getIsSearching(mob) || EntityHelper.getIsPatrolling(mob);

                if (isAlertSensible) {
                    if (currentAlert > 40) {
                        entry.setValue(currentAlert - decayRate);
                    } else {
                        entry.setValue(40.0);
                    }
                } else {
                    double newAlert = currentAlert - decayRate;
                    if (newAlert <= 0 || isOutOfBounds) {
                        iterator.remove();
                    } else {
                        entry.setValue(newAlert);
                    }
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

                                    int allyHearingRange = DatapackHelper.getMobListeningRange(mob);

                                    if (ally.distanceToSqr(mob) <= allyHearingRange * allyHearingRange && ally.hasLineOfSight(player)) {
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
                    int mobVisionRange = DatapackHelper.getMobVisionRange(observer);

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

            AABB broadSearchArea = new AABB(player.blockPosition()).inflate(MAX_DETECTION_RANGE);
            List<Mob> nearbyMobs = player.level().getEntitiesOfClass(Mob.class, broadSearchArea);

            for (Mob mob : nearbyMobs) {
                double mobHearingRange = DatapackHelper.getMobListeningRange(mob);

                double distanceSqr = player.distanceToSqr(mob);

                if (distanceSqr <= mobHearingRange * mobHearingRange) {
                    float perceivedSound = StealthHelper.getPerceivedMovementFactor(player, mob);
                    double currentAlert = EntityHelper.getSightLevel(player, mob);

                    EntityHelper.setSightLevel(player, mob, Math.min(100, currentAlert + perceivedSound));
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
                int mobHearingRange = DatapackHelper.getMobListeningRange(mob);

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
            int totalVisionPenalties = StealthHelper.calculateVisionPenalties(mob);
            int totalListeningPenalties = StealthHelper.calculateListeningPenalties(mob);

            mob.getData(ModDataAttachments.MOB_DATA).setVisionRangePenalty(totalVisionPenalties);
            mob.getData(ModDataAttachments.MOB_DATA).setListeningRangePenalty(totalListeningPenalties);
        }
    }

}