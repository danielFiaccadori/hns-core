package net.dndats.hackersandslashers.impl.combat.mechanics.stealth;

import net.dndats.hackersandslashers.common.data.MobNeuralController;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.config.ServerConfig;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.CauseType;
import net.dndats.hackersandslashers.utils.helper.*;
import net.minecraft.server.level.ServerPlayer;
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
import net.dndats.hackersandslashers.common.setup.ModTags;

//                                                              .---.
//                                                               /  .  \
//                                                              |\_/|   |
//                                                              |   |  /|
//   .----------------------------------------------------------------' |
//  /  .-.                                                              |
// |  /   \                                                             |
// | |\_.  |                                                            |
// |\|  | /|                                                            |
// | `---' |                                                            |
// |       |                                                            |
// |       |                                                           /
// |       |----------------------------------------------------------'
// \       |
//  \     /
//   `---'

public class StealthManager {

    public static void stealthBehaviorByTargeting(LivingChangeTargetEvent event) {
        if ((event.getEntity() instanceof Mob mob && event.getNewAboutToBeSetTarget() instanceof Player player)) {
            if (event.getEntity().level().isClientSide()) return;

            double alertLevel = EntityHelper.getSightLevel(player, mob);

            if (DatapackHelper.hasMobTrueVision(mob)) {
                EntityHelper.addSuspicionEntry(mob, player, CauseType.Visual.VISUAL_PLAYER);
                EntityHelper.decreasePatience(mob, 100);
                TargetSelectorHelper.addTarget(player, mob);
                return;
            }

            if (alertLevel >= 60) EntityHelper.addSuspicionEntry(mob, player, CauseType.Visual.VISUAL_PLAYER);
            if (alertLevel >= 90) {
                // Decreases patience to 0%
                EntityHelper.decreasePatience(mob, 100);
                TargetSelectorHelper.addTarget(player, mob);
            } else {
                // Prevents targeting from happening
                event.setCanceled(true);
            }
        }
    }

    public static void mobVisualPerception(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof Mob mob && !mob.level().isClientSide()) {

            // Gets the maximum detection range of the mob (Max between listening and vision)
            double maxVisionRange = DatapackHelper.getMobVisionRange(mob);

            // Cancels the resourceful task if there aren't any nearby player
            boolean anyClose = mob.level().players()
                    .stream()
                    .anyMatch(p -> p.distanceToSqr(mob) <= maxVisionRange * maxVisionRange);
            if (!anyClose) return;

            // Creates a list of players within this maximum range
            AABB broadSearchArea = mob.getBoundingBox().inflate(maxVisionRange);
            List<Player> nearbyPlayers = mob.level().getEntitiesOfClass(Player.class, broadSearchArea);

            for (Player player : nearbyPlayers) {
                if (mob.distanceToSqr(player) <= maxVisionRange * maxVisionRange) {
                    if (StealthHelper.isOnViewRadius(mob, player)) {
                        double oldAlertLevel = EntityHelper.getSightLevel(player, mob);
                        double alertPoints = calculateSightPoints(player, mob);
                        double newAlertLevel = Math.clamp(oldAlertLevel + alertPoints, 0, 100);

                        EntityHelper.setSightLevel(player, mob, newAlertLevel);

                        if (oldAlertLevel < 100 && newAlertLevel >= 100) {
                            spreadLocalSightLevel(mob, player);
                        }
                    }
                }
            }
        }
    }

    @Deprecated(since = "1.1.4-beta6")
    public static void trueVision(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof Mob mob && !mob.level().isClientSide()) {
            if (DatapackHelper.hasMobTrueVision(mob)) {
                double maxPerceptionRange = DatapackHelper.getMobMaxPerceptionRange(mob);

                // Creates a list of players within this maximum range
                AABB broadSearchArea = mob.getBoundingBox().inflate(maxPerceptionRange);
                List<ServerPlayer> nearbyPlayers = mob.level().getEntitiesOfClass(ServerPlayer.class, broadSearchArea);

                for (ServerPlayer player : nearbyPlayers) {
                    EntityHelper.setSightLevel(player, mob, 100);
                }
            }
        }
    }

    public static void spreadLocalSightLevel(Mob alerter, Player target) {
        if (DatapackHelper.hasMobCollectivePerception(alerter)) {
            double leashRange = DatapackHelper.getMobLeashRange(alerter);

            AABB alertArea = alerter.getBoundingBox().inflate(leashRange);

            alerter.level().getEntitiesOfClass(alerter.getClass(), alertArea)
                    .forEach(ally -> {
                        if (ally == alerter) return;
                        double maxDetectionForMob = DatapackHelper.getMobMaxPerceptionRange(alerter);

                        if (ally.distanceToSqr(alerter) <= maxDetectionForMob * maxDetectionForMob) {

                            if (DatapackHelper.hasMobCollectivePerception(ally)) {
                                EntityHelper.setSightLevel(target, ally, 100);
                            } else {
                                if (EntityHelper.getSightLevel(target, ally) < 60) {
                                    EntityHelper.setSightLevel(target, ally, 60);
                                }
                            }
                            EntityHelper.addSuspicionEntry(ally, target, CauseType.Environment.ALERT_ALLY);
                        }
                    });

        }
    }

    /**
     * This method calculates the probability of the player being targeted based on its environment.
     * The amount is calculated by points, where the default base score is of 10.
     *
     * @param player : the player in context
     * @param mob:   the mob in context
     * @return the amount of points, or "visibility" of the player to the mob in context
     */

    private static double calculateSightPoints(Player player, Mob mob) {
        double points = 0;

        points -= StealthHelper.getSneakiness(player);
        points -= player.isInvisible() ? 80 : 0;
        points += StealthHelper.isOnPersonalSpace(player, mob) ? 100 : 0;

        // Prevents target loss while in combat (only inside LoS)
        if (EntityHelper.hasLoS(player, mob)) {
            points += TargetSelectorHelper.containsTarget(player, mob) || EntityHelper.isInCombatWithPlayer(player, mob) ? 100 : 0;
        }

        if (StealthHelper.isOnFov(mob, player)) {
            points += DatapackHelper.hasMobTrueVision(mob) ? 100 : 0;

            points += StealthHelper.getDynamicSightWeight(player, mob);
            points += StealthHelper.getDynamicLightWeight(player, mob);
        }

        return Math.clamp(points, 0, 100);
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
                .getEntitiesOfClass(Mob.class, new AABB(player.position(), player.position()).inflate(UPDATE_RANGE))
                .stream()
                .max(Comparator.comparingDouble(mob -> EntityHelper.getSightLevel(player, mob)));

        double visibility = mostAlertMob.map(mob -> EntityHelper.getSightLevel(player, mob)).orElse(0.0);
        PlayerHelper.updateVisibilityLevel(player, visibility);
    }

    private static final double UPDATE_RANGE = 64.0;

    /**
     * This method manages the continuity of alert level to aggressive mobs
     *
     * @param event: the event responsible by managing the alert state
     */

    public static void decayMobAlert(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof Mob mob && !mob.level().isClientSide()) {
            MobNeuralController data = mob.getData(ModDataAttachments.MOB_DATA);
            Map<UUID, Double> alerts = data.getSightedPlayers();

            if (alerts.isEmpty()) return;

            for (UUID playerId : new HashSet<>(alerts.keySet())) {
                Player player = mob.level().getPlayerByUUID(playerId);
                Double currentAlert = alerts.get(playerId);

                if (player == null || currentAlert == null) {
                    alerts.remove(playerId);
                    continue;
                }

                double maxPerceptionRange = DatapackHelper.getMobMaxPerceptionRange(mob);
                if (player.distanceToSqr(mob) > maxPerceptionRange * maxPerceptionRange) {
                    EntityHelper.setSightLevel(player, mob, 0);
                    continue;
                }

                boolean isAlertSensible = (EntityHelper.getIsSearching(mob) && DatapackHelper.canMobLookAround(mob)) 
                                       || (EntityHelper.getIsInvestigating(mob) && DatapackHelper.canMobSearchTarget(mob));
                if (isAlertSensible && currentAlert <= 40) {
                    EntityHelper.setSightLevel(player, mob, 40.0);
                    continue;
                }

                double decayRate;

                if (currentAlert >= 90) {
                    decayRate = 1.0;
                } else if (currentAlert >= 40) {
                    decayRate = 1.5;
                } else {
                    decayRate = 2.0;
                }

                double newAlert = currentAlert - decayRate;

                EntityHelper.setSightLevel(player, mob, newAlert);
            }
        }
    }

    /**
     * Those methods manage multiple behaviors related to stealth
     */

    public static void onHitBehavior(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof Player player && event.getEntity() instanceof Mob mob) {
            if (player.level().isClientSide()) return;
            if (mob instanceof AgeableMob) return;

            boolean isInstakill = mob.getPersistentData().getBoolean("was_assassinated"); // Check if the ohAttack is lethal in one hit
            double leashRange = DatapackHelper.getMobLeashRange(mob);

            // Check if the mob was seen before deciding alert propagation
            boolean wasSeen = wasMobSeen(mob, player);

            if (EntityHelper.getSightLevel(player, mob) < 100 && !(event.getAmount() >= mob.getHealth())) {
                EntityHelper.setSightLevel(player, mob, 100);
                EntityHelper.addSuspicionEntry(mob, player, CauseType.Visual.VISUAL_PLAYER);

                if (isInstakill && !wasSeen && PlayerHelper.getVisibilityLevel(player) < 10) {
                    return;
                }

                AABB alertArea = mob.getBoundingBox().inflate(leashRange);

                mob.level().getEntitiesOfClass(mob.getClass(), alertArea)
                        .forEach(ally -> {
                            if (ally == mob) return;

                            double allyHearingRange = DatapackHelper.getMobListeningRange(mob);

                            if ((ally.distanceToSqr(mob) <= allyHearingRange * allyHearingRange && ally.hasLineOfSight(player))
                                    || DatapackHelper.hasMobCollectivePerception(mob)) {
                                EntityHelper.addSuspicionEntry(ally, player, CauseType.Environment.ALERT_ALLY);
                                EntityHelper.setSightLevel(player, ally, 100);
                            }
                        });
            }
        }
    }

    private static boolean wasMobSeen(Mob victim, Player attacker) {
        double mobVisionRange = DatapackHelper.getMobVisionRange(victim);
        AABB broadSearchArea = victim.getBoundingBox().inflate(mobVisionRange);
        List<Mob> potentialWitnesses = victim.level().getEntitiesOfClass(Mob.class, broadSearchArea);

        // Ignore the victim itself
        // Check if the observer has line-of-sight to the victim
        // Someone saw the kill!
        return potentialWitnesses.stream()
                .filter(observer -> observer != victim)
                .anyMatch(observer -> observer.distanceToSqr(victim) <= mobVisionRange * mobVisionRange &&
                        observer.hasLineOfSight(victim) &&
                        StealthHelper.isOnFov(observer, attacker));
    }

    public static void mobListenMovement(PlayLevelSoundEvent.AtPosition event) {
        if (event.getLevel().isClientSide() || event.getSound() == null) {
            return;
        }

        String soundName = event.getSound().value().getLocation().getPath().toLowerCase();
        if (soundName.contains("teleport") || soundName.contains("tp")) {
            return;
        }

        if (event.getSound().toString().contains("step")) {
            AABB playerSearchArea = new AABB(event.getPosition(), event.getPosition()).inflate(1.5);
            List<Player> playersNearSound = event.getLevel().getEntitiesOfClass(Player.class, playerSearchArea);
            if (playersNearSound.isEmpty()) {
                return;
            }

            Player player = playersNearSound.getFirst();

            if (player.getActiveEffects().stream().anyMatch(effect -> effect.getEffect().is(ModTags.Effects.ABSOLUTE_STEALTH))) {
                return;
            }

            StealthHelper.processPlayerStepSound(event.getOriginalVolume(), player);
        }
    }

    public static void mobListenActions(PlayLevelSoundEvent.AtPosition event) {
        if (event.getLevel().isClientSide()) return;
        if (event.getSource() != SoundSource.PLAYERS && event.getSource() != SoundSource.BLOCKS) return;
        if (event.getSound() == null) return;

        SoundEvent sound = event.getSound().value();
        String soundName = sound.getLocation().getPath().toLowerCase();
        if (soundName.contains("teleport") || soundName.contains("tp")) {
            return;
        }

        if (ServerConfig.isSoundAllowed(sound)) {

            AABB broadSearchArea = new AABB(event.getPosition(), event.getPosition()).inflate(UPDATE_RANGE);
            List<Mob> nearbyMobs = event.getLevel().getEntitiesOfClass(Mob.class, broadSearchArea);

            List<Player> playersNearSound = event.getLevel().getEntitiesOfClass(Player.class, new AABB(event.getPosition(), event.getPosition()).inflate(5));
            if (playersNearSound.isEmpty()) return;
            Player closestPlayer = playersNearSound.getFirst();

            if (closestPlayer.getActiveEffects().stream().anyMatch(effect -> effect.getEffect().is(ModTags.Effects.ABSOLUTE_STEALTH))) {
                return;
            }

            for (Mob mob : nearbyMobs) {
                double mobHearingRange = DatapackHelper.getMobListeningRange(mob);

                if (mob.position().distanceToSqr(event.getPosition()) <= mobHearingRange * mobHearingRange) {
                    if (mob instanceof Monster monster) {
                        EntityHelper.addSuspicionEntry(monster, closestPlayer, CauseType.Sound.SOUND_INTERACTION);
                        
                        if (EntityHelper.getSightLevel(closestPlayer, mob) < 40) {
                            EntityHelper.setSightLevel(closestPlayer, mob, 40.0);
                        }
                    }
                }
            }
        }
    }

    public static void projectileImpactBehavior(ProjectileImpactEvent event) {
        if (event.getEntity().level().isClientSide()) return;

        Entity projectile = event.getProjectile();

        if (event.getProjectile().getOwner() instanceof Player player) {

            AABB broadSearchArea = projectile.getBoundingBox().inflate(UPDATE_RANGE);
            List<Mob> nearbyMobs = projectile.level().getEntitiesOfClass(Mob.class, broadSearchArea);

            for (Mob mob : nearbyMobs) {
                double mobHearingRange = DatapackHelper.getMobListeningRange(mob);

                if (mob.position().distanceToSqr(projectile.position()) <= mobHearingRange * mobHearingRange &&
                        !event.getRayTraceResult().getType().equals(HitResult.Type.ENTITY)) {

                    if (mob instanceof Monster monster) {
                        if (StealthHelper.isOnFov(mob, player)) {
                            EntityHelper.addSuspicionEntry(monster, player, CauseType.Sound.SOUND_PROJECTILE);
                        } else {
                            EntityHelper.addSuspicionEntry(monster, projectile, CauseType.Sound.SOUND_PROJECTILE);
                        }
                        
                        // Ensures player receives visual feedback that mob is investigating projectile
                        if (EntityHelper.getSightLevel(player, mob) < 40) {
                            EntityHelper.setSightLevel(player, mob, 40.0);
                        }
                    }
                }
            }

        }
    }

    public static void calculateMobPenalties(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof Mob mob) {
            double totalVisionPenalties = StealthHelper.calculateVisionRangePenalties(mob);
            double totalListeningPenalties = StealthHelper.calculateListeningRangePenalties(mob);

            mob.getData(ModDataAttachments.MOB_DATA).setVisionRangePenalty(totalVisionPenalties);
            mob.getData(ModDataAttachments.MOB_DATA).setListeningRangePenalty(totalListeningPenalties);
            mob.getData(ModDataAttachments.MOB_DATA).setListeningRangePenalty(totalListeningPenalties);
        }
    }

}