package net.dndats.hackersandslashers.impl.combat.mechanics.stealth;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.MobData;
import net.dndats.hackersandslashers.common.setup.ModData;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public class Stealth {

    /**
     * This method represents the stealth mechanic behavior.
     *
     * @param event: the event responsible by changing the behavior of aware mobs
     */

    public static void stealthBehaviorByTargeting(LivingChangeTargetEvent event) {

        /*
                                                      Welcome to the
                                           --{ 🔹 STEALTH'O METER HEART:D 🔹 }--

                         This class and methods tries to simulate a detection system for
                         Minecraft's vanilla entities. All methods here represents the behavior
                         of this function.

         */

        if (((event.getEntity() instanceof Mob mob) && event.getNewAboutToBeSetTarget() instanceof Player player)) {

            double alertLevel = EntityHelper.getSightLevel(mob);

            if (alertLevel == 0) {
                EntityHelper.resetCurrentTargetId(mob);
            }

            if (alertLevel == 100) {
                TargetSelectorHelper.addTarget(player, mob);
            }

            EntityHelper.setCurrentTargetId(mob, player);

            if (alertLevel < 60 && !EntityHelper.isInCombatWithPlayer(player, mob)) {
                mob.setTarget(null);
            }

            if (alertLevel < 60) {
                event.setNewAboutToBeSetTarget(null);
            }

            if (PlayerHelper.getVisibilityLevel(player) > 60) {
                EntityHelper.addMobPotentialTarget(mob, player);
            }

            if (HackersAndSlashers.serverConfig.hasTrueVision(mob)) {
                EntityHelper.setSightLevel(mob, Math.min(100, Math.max(0, alertLevel + 20)));
            }

        }

    }

    public static void mobVisionPerception(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof Mob mob) {
            if (!HackersAndSlashers.serverConfig.hasTrueVision(mob)) {

                AABB broadSearchArea = mob.getBoundingBox().inflate(MAX_DETECTION_RANGE);
                List<Player> nearbyPlayers = mob.level().getEntitiesOfClass(Player.class, broadSearchArea);

                boolean anyPlayerSeen = false;
                double maxAlert = 0;
                double alertLevel = EntityHelper.getSightLevel(mob);

                for (Player player : nearbyPlayers) {
                    int mobVisionRange = DatapackHelper.getMobVisionRange(mob);

                    if (mob.distanceToSqr(player) <= mobVisionRange * mobVisionRange && EntityHelper.canSee(player, mob)) {
                        double alertPoints = calculateAlertPoints(player, mob);
                        maxAlert = Math.max(maxAlert, alertPoints);
                        anyPlayerSeen = true;

                    }
                }

                if (anyPlayerSeen) {
                    EntityHelper.setSightLevel(mob, Math.min(100, alertLevel + maxAlert));
                } else {
                    if (alertLevel > 0) {
                        EntityHelper.setSightLevel(mob, alertLevel - 1);
                    }
                }

            } else {
                double alertLevel = EntityHelper.getSightLevel(mob);
                EntityHelper.setSightLevel(mob, Math.min(100, Math.max(0, alertLevel + 20)));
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
        points -= player.isInvisible() && HackersAndSlashers.serverConfig.invisibility_impact_stealthiness ? 50 : 0;

        if (EntityHelper.canSee(player, mob)) {
            points += StealthHelper.getDynamicSightWeight(player, mob);
            points += StealthHelper.getDynamicLightWeight(player);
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

        Vec3 surroundings = player.position();

        Optional<Mob> mostAlertMob = player.level()
                .getEntitiesOfClass(Mob.class, new AABB(surroundings, surroundings).inflate(MAX_DETECTION_RANGE),
                        mob -> isMobTrackingPlayer(mob, player))
                .stream()
                .max(Comparator.comparingDouble(EntityHelper::getSightLevel));

        PlayerHelper.updateVisibilityLevel(player, mostAlertMob.map(EntityHelper::getSightLevel).orElse(0.0));
    }

    /**
     * Ensures that only mobs tracking this specific player are considered.
     * Prevents multiplayer stealth interference.
     */

    private static boolean isMobTrackingPlayer(Mob mob, Player player) {
        MobData data = mob.getData(ModData.MOB_DATA);
        return data.getSightLevel() > 0 && (
                (mob instanceof AgeableMob ||
                        (!data.getCurrentTarget().isEmpty() && data.getCurrentTarget().equals(player.getUUID().toString()) || TargetSelectorHelper.containsTarget(player, mob)))
        );
    }

    /**
     * This method manages the continuity of alert level to aggressive mobs
     *
     * @param event: the event responsible by managing the alert state
     */

    public static void mobAlert(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof Mob mob) {
            if (!HackersAndSlashers.serverConfig.hasTrueVision(mob)) {
                if (EntityHelper.hasMobPotentialTargets(mob)) {
                    // If sight level is below 50, reset it to 50
                    if (EntityHelper.getSightLevel(mob) < 50) {
                        EntityHelper.setSightLevel(mob, 50);
                    }
                    // Otherwise, let it decay normally but not below 50
                    else {
                        EntityHelper.setSightLevel(mob, EntityHelper.getSightLevel(mob) - 1);
                    }
                } else {
                    // If no memories, let sight level drop to 0 normally
                    if (EntityHelper.getSightLevel(mob) > 0) {
                        EntityHelper.setSightLevel(mob, EntityHelper.getSightLevel(mob) - 1);
                    }
                }
            } else {
                if (EntityHelper.getSightLevel(mob) > 0 && mob.getTarget() == null) {
                    EntityHelper.setSightLevel(mob, EntityHelper.getSightLevel(mob) - 1);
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

            if (EntityHelper.getSightLevel(mob) < 100 && !(event.getAmount() >= mob.getHealth())) {
                EntityHelper.setSightLevel(mob, 100);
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
                                        EntityHelper.setSightLevel(ally, 100);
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
                    double currentAlert = EntityHelper.getSightLevel(mob);

                    EntityHelper.setSightLevel(mob, Math.min(100, currentAlert + perceivedSound));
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

            mob.getData(ModData.MOB_DATA).setVisionRangePenalty(totalVisionPenalties);
            mob.getData(ModData.MOB_DATA).setListeningRangePenalty(totalListeningPenalties);
        }
    }

}