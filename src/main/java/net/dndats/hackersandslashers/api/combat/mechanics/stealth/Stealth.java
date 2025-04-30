package net.dndats.hackersandslashers.api.combat.mechanics.stealth;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.MobData;
import net.dndats.hackersandslashers.common.setup.ModData;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.dndats.hackersandslashers.utils.helper.TargetSelectorHelper;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class Stealth {

    private static final AABB REUSABLE_AABB = new AABB(Vec3.ZERO, Vec3.ZERO).inflate(0);

    /**
     * This method represents the stealth mechanic behavior.
     *
     * @param event: the event responsible by changing the behavior of aware mobs
     */

    public static void stealthBehavior(LivingChangeTargetEvent event) {

        /*
                                                   Welcome to the
                                           --{ STEALTH'O METER HEART:D }--

                         This class and methods tries to simulate a detection system for
                         Minecraft's vanilla entities. All methods here represents the behavior
                         of this function.

            */

        if (((event.getEntity() instanceof Mob mob) && event.getNewAboutToBeSetTarget() instanceof Player player)) {
            if (!HackersAndSlashers.serverConfig.hasTrueVision(mob) ) {

                // CALCULATE ALERT POINTS AND GET MOBS ALERT LEVEL

                double alertPoints = calculateAlertPoints(player, mob);
                double alertLevel = EntityHelper.getSightLevel(mob);
                boolean isBeingSeen = EntityHelper.canSee(player, mob);

                EntityHelper.setCurrentTargetId(mob, player);

                // MAKES THE MOB REMEMBER PLAYERS THAT HAVE BEEN SLIGHTLY SEEN

                if (PlayerHelper.getVisibilityLevel(player) > 60) {
                    // If a mob slightly saw the player, then it remember of him
                    EntityHelper.makeMobRemember(mob, player);
                }

                // CANCELS TARGETING FOR MOBS WHO AREN'T AWARE

                if (alertLevel < 50) {
                    if (!EntityHelper.isInCombatWithPlayer(player, mob)) {
                        mob.setTarget(null);
                    }
                }

                // MANAGES MOB DATA

                if (isBeingSeen) {
                    if (alertLevel < 100) {
                        double newAlertLevel = Math.min(100, Math.max(0, alertLevel + alertPoints));
                        EntityHelper.setSightLevel(mob, newAlertLevel);
                    }
                } else {
                    if (EntityHelper.getSightLevel(mob) == 0) {
                        EntityHelper.resetCurrentTargetId(mob);
                    }
                }

                // CANCELS TARGETING FOR MOBS WHO AREN'T AWARE (before targeting)

                // Here changed "!EntityHelper.isInCombatWithPlayer(player, mob)"
                if (alertLevel < 90 && !EntityHelper.isInCombatWithPlayer(player, mob)) {
                    event.setCanceled(true);
                }

            } else {
                double alertLevel = EntityHelper.getSightLevel(mob);
                EntityHelper.setSightLevel(mob, Math.min(100, Math.max(0, alertLevel + 20)));
                EntityHelper.setCurrentTargetId(mob, player);
                if (!HackersAndSlashers.serverConfig.isPatrolBlacklisted(mob)) {
                    EntityHelper.makeMobRemember(mob, player);
                }
            }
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

    private static double calculateAlertPoints(Player player, Mob mob) {
        double points = 0;

        points -= StealthHelper.getSneakiness(player);

        points += StealthHelper.getDynamicMovementFactor(player);
        points += StealthHelper.getDynamicSightWeight(player, mob);
        points += StealthHelper.getDynamicLightWeight(player);
        points -= player.isInvisible() && HackersAndSlashers.serverConfig.invisibility_impact_stealthiness ? 75 : 0;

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
                .getEntitiesOfClass(Mob.class, new AABB(surroundings, surroundings).inflate(64),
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
                (mob instanceof AgeableMob ageableMob && (Objects.equals(ageableMob.getLastAttacker(), player)) ||
                        (!data.getCurrentTarget().isEmpty() && data.getCurrentTarget().equals(player.getUUID().toString()) || TargetSelectorHelper.containsTarget(player, mob)))
        );
    }

    /**
     * This method manages the continuity of alert level to aggressive and passive mobs
     *
     * @param event: the event responsible by managing the alert state
     */

    public static void mobAlert(EntityTickEvent event) {
        if (event.getEntity() instanceof Mob mob) {
            if (!HackersAndSlashers.serverConfig.hasTrueVision(mob)) {
                if (EntityHelper.hasMobMemories(mob)) {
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
        } else {
            if (event.getEntity() instanceof AgeableMob ageableMob) {
                if (ageableMob.isPanicking()) {
                    EntityHelper.setSightLevel(ageableMob, 100);
                } else {
                    EntityHelper.setSightLevel(ageableMob, 0);
                }
            }
        }
    }

    /**
     * Those methods manage multiple behaviors related to stealth
     *
     */

    private static final double LISTENING_RADIUS = HackersAndSlashers.serverConfig.mobs_listening_radius;

    public static void onHitBehavior(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof Player player && event.getEntity() instanceof Mob mob) {
            double damage = event.getAmount(); // Damage from the attack
            double health = mob.getHealth();  // Mob's current health before hit
            boolean isInstakill = damage >= health; // Check if the attack is lethal in one hit

            // Check if the mob was seen before deciding alert propagation
            boolean wasSeen = wasMobSeen(mob, player);

            if (EntityHelper.getSightLevel(mob) < 100 && !(event.getAmount() >= mob.getHealth())) {
                EntityHelper.setSightLevel(mob, 100);
                EntityHelper.makeMobRemember(mob, player);

                if (HackersAndSlashers.serverConfig.should_mobs_alert_others) {
                    {
                        // If it was an unseen instakill, don't propagate alert
                        if (isInstakill && !wasSeen && PlayerHelper.getVisibilityLevel(player) < 10) {
                            return;
                        }

                        // Propagate alert to nearby mobs ONLY if the kill was seen
                        AABB searchBox = REUSABLE_AABB.move(player.getX(), player.getY(), player.getZ()).inflate(HackersAndSlashers.serverConfig.mobs_alert_others_radius);
                        mob.level().getEntitiesOfClass(mob.getClass(), searchBox)
                                .forEach(assignedMob -> {
                                    if (assignedMob.hasLineOfSight(player)) {
                                        EntityHelper.makeMobRemember(assignedMob, player);
                                        EntityHelper.setSightLevel(assignedMob, 100);
                                    }
                                });

                    }
                }
            }
        }
    }

    private static boolean wasMobSeen(Mob victim, Player attacker) {
        AABB visionCheckBox = REUSABLE_AABB.move(victim.getX(), victim.getY(), victim.getZ()).inflate(HackersAndSlashers.serverConfig.mobs_alert_others_radius);
        List<Mob> nearbyMobs = victim.level().getEntitiesOfClass(Mob.class, visionCheckBox);

        // Ignore the victim itself
        // Check if the observer has line-of-sight to the victim
        // Someone saw the kill!
        return nearbyMobs.stream().filter(observer -> observer != victim)
                .anyMatch(observer -> observer.hasLineOfSight(victim) && !StealthHelper.isBehind(observer, attacker)); // No one saw it, so alert won't spread
    }

    public static void playerInteractWithInteractableBlockBehavior(PlayerInteractEvent.RightClickBlock event) {
        if (HackersAndSlashers.serverConfig.should_mobs_listen_player_interactions) {
            Player player = event.getEntity();
            if (PlayerHelper.isPointingAtInteractable(player)) {
                AABB searchBox = REUSABLE_AABB.move(player.getX(), player.getY(), player.getZ()).inflate(LISTENING_RADIUS);
                player.level().getEntitiesOfClass(Monster.class, searchBox)
                        .forEach(listenerMob -> EntityHelper.makeMobRemember(listenerMob, player));
            }
        }
    }

    public static void blockBreakBehavior(BlockEvent.BreakEvent event) {
        if (HackersAndSlashers.serverConfig.should_mobs_listen_player_actions) {
            Player player = event.getPlayer();
            AABB searchBox = REUSABLE_AABB.move(player.getX(), player.getY(), player.getZ()).inflate(LISTENING_RADIUS);
            player.level().getEntitiesOfClass(Monster.class, searchBox)
                    .forEach(listenerMob -> EntityHelper.makeMobRemember(listenerMob, player));
        }
    }

    public static void projectileImpactBehavior(ProjectileImpactEvent event) {
        if (HackersAndSlashers.serverConfig.should_mobs_listen_player_actions) {
            if (event.getProjectile().getOwner() instanceof Player player) {
                Entity projectile = event.getProjectile();
                AABB searchBox = REUSABLE_AABB.move(projectile.getX(), projectile.getY(), projectile.getZ()).inflate(LISTENING_RADIUS);
                projectile.level().getEntitiesOfClass(PathfinderMob.class, searchBox)
                        .forEach(listenerMob -> {
                            if (listenerMob.hasLineOfSight(projectile) && !event.getRayTraceResult().getType().equals(HitResult.Type.ENTITY)) {
                                EntityHelper.makeMobRemember(listenerMob, projectile);
                            }
                        });
            }
        }
    }

}