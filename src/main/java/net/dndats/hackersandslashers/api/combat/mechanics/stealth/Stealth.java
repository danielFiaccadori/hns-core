package net.dndats.hackersandslashers.api.combat.mechanics.stealth;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.MobData;
import net.dndats.hackersandslashers.common.setup.ModData;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;

public class Stealth {

    private static final double IS_INVISIBLE_WEIGHT = 80;
    private static final double ON_BUSH_WEIGHT = 60;
    private static final double LAST_ATTACKER_WEIGHT = 60;
    private static final double IN_SIGHT_WEIGHT = 30;
    private static final double CROUCHING_WEIGHT = 25;
    private static final double RAINING_WEIGHT = 20;
    private static final double USING_ITEM_WEIGHT = 10;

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

        if ((event.getEntity() instanceof Mob mob) && event.getNewAboutToBeSetTarget() instanceof Player player) {
            if (!HackersAndSlashers.serverConfig.isBlacklisted(mob)) {

                // CALCULATE ALERT POINTS AND GET MOBS ALERT LEVEL

                double alertPoints = calculateAlertPoints(player, mob);
                double alertLevel = EntityHelper.getSightLevel(mob);
                boolean isBeingSeen = EntityHelper.canSee(player, mob);

                EntityHelper.setCurrentTargetId(mob, player);

                // MAKES THE MOB REMEMBER PLAYERS THAT HAVE BEEN SLIGHTLY SEEN

                if (PlayerHelper.getVisibilityLevel(player) > 40) {
                    // If a mob slightly saw the player, then it remember of him
                    EntityHelper.makeMobRemember(mob, player);
                }

                // CANCELS TARGETING FOR MOBS WHO AREN'T AWARE

                if (alertLevel == 0) {
                    if (!EntityHelper.isInCombatWithPlayer(player, mob)) {
                        mob.setTarget(null);
                    }
                }

                // MANAGES MOB DATA

                if (isBeingSeen) {
                    if (alertLevel < 100) {
                        double newAlertLevel = Math.min(100, Math.max(0, alertLevel + alertPoints));
                        EntityHelper.setSightLevel(mob, newAlertLevel);
                        EntityHelper.setAlert(mob, true);
                    }
                } else {
                    if (EntityHelper.getSightLevel(mob) == 0) {
                        EntityHelper.resetCurrentTargetId(mob);
                    }
                    EntityHelper.setAlert(mob, false);
                }

                // CANCELS TARGETING FOR MOBS WHO AREN'T AWARE (before targeting)

                if (alertLevel < 90) {
                    event.setCanceled(true);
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
        double points;
        double fovPenalty = 0;
        double distance = EntityHelper.getDistanceBetweenEntities(player, mob);

        // Beneficial scaling
        double negativePoints = 0;
        negativePoints -= (int) distance;
        negativePoints -= (int) StealthHelper.getSneakiness(player);
        negativePoints -= (player.level().isRaining() || player.level().isThundering()) ? RAINING_WEIGHT : 0;
        negativePoints -= !EntityHelper.getIsPatrolling(mob) ? 20 : 0;
        negativePoints -= player.isCrouching() ? CROUCHING_WEIGHT : 0;
        negativePoints -= player.isInvisible() ? IS_INVISIBLE_WEIGHT : 0;
        negativePoints -= StealthHelper.isOnBush(player) ? ON_BUSH_WEIGHT : 0;

        // Maleficial scaling
        double positivePoints = 0;
        positivePoints += StealthHelper.getDynamicLightWeight(player);
        positivePoints += EntityHelper.getIsPatrolling(mob) ? 10 : 0;
        positivePoints += !player.isCrouching() ? 10 : 0;
        positivePoints += EntityHelper.isInCombatWithPlayer(player, mob) ? LAST_ATTACKER_WEIGHT : 0;
        positivePoints += StealthHelper.getMovementFactor(player);
        positivePoints += StealthHelper.isInSight(player) ? IN_SIGHT_WEIGHT : 0;
        positivePoints += player.isUsingItem() ? USING_ITEM_WEIGHT : 0;

        fovPenalty += StealthHelper.isPlayerBehind(mob, player) ? 1 : 2;

        float armorPenalty = StealthHelper.getArmorStealthReductionFactor(player);
        points = (negativePoints / armorPenalty) + positivePoints * fovPenalty;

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

        StealthHelper.mobAlertSetter(player);
        Vec3 surroundings = player.position();

        Optional<Mob> mostAlertMob = player.level()
                .getEntitiesOfClass(Mob.class, new AABB(surroundings, surroundings).inflate(32),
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
        MobData data = mob.getData(ModData.MOB_DETECTABILITY);
        return data.getSightLevel() > 0 && (
                (mob instanceof AgeableMob ageableMob && Objects.equals(ageableMob.getLastAttacker(), player)) ||
                        (!data.getCurrentTarget().isEmpty() && data.getCurrentTarget().equals(player.getUUID().toString()))
        );
    }

    /**
     * This method manages the continuity of alert level to aggressive and passive mobs
     *
     * @param event: the event responsible by managing the alert state
     */

    public static void mobAlert(EntityTickEvent event) {
        if (event.getEntity() instanceof Mob mob) {
            if (EntityHelper.getSightLevel(mob) > 0) {
                EntityHelper.setSightLevel(mob, EntityHelper.getSightLevel(mob) - 1);
            }
        } else {
            if (event.getEntity() instanceof AgeableMob ageableMob) {
                if (ageableMob.isPanicking()) {
                    EntityHelper.setAlert(ageableMob, true);
                    EntityHelper.setSightLevel(ageableMob, 100);
                } else {
                    EntityHelper.setAlert(ageableMob, false);
                    EntityHelper.setSightLevel(ageableMob, 0);
                }
            }
        }
    }

    /**
     * Those methods manage multiple behaviors related to stealth
     *
     */

    private static final double HIT_RADIUS = 12.0;
    private static final double BREAK_RADIUS = 6.0;
    private static final double IMPACT_RADIUS = 6.0;
    private static final AABB REUSABLE_AABB = new AABB(Vec3.ZERO, Vec3.ZERO).inflate(HIT_RADIUS);

    public static void onHitBehavior(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof Player player && event.getEntity() instanceof Mob mob) {
            if (EntityHelper.getSightLevel(mob) < 100) {
                EntityHelper.setSightLevel(mob, EntityHelper.getSightLevel(mob) + 100);
                if (mob.getTarget() == player) {
                    AABB searchBox = REUSABLE_AABB.move(player.getX(), player.getY(), player.getZ());
                    mob.level().getEntitiesOfClass(mob.getClass(), searchBox)
                            .forEach(assignedMob -> {
                                if (assignedMob.hasLineOfSight(player)) {
                                    EntityHelper.makeMobRemember(mob, player);
                                }
                            });
                }
            }
        } else if (event.getSource().getEntity() instanceof Mob mob && event.getEntity() instanceof Player player) {
            AABB searchBox = REUSABLE_AABB.move(player.getX(), player.getY(), player.getZ());
            mob.level().getEntitiesOfClass(mob.getClass(), searchBox)
                    .forEach(assignedMob -> {
                        if (assignedMob.hasLineOfSight(player)) {
                            EntityHelper.makeMobRemember(mob, player);
                        }
                    });
        }
    }

    public static void blockBreakBehavior(BlockEvent.BreakEvent event) {
        Player player = event.getPlayer();
        AABB searchBox = REUSABLE_AABB.move(player.getX(), player.getY(), player.getZ()).inflate(BREAK_RADIUS);
        player.level().getEntitiesOfClass(PathfinderMob.class, searchBox)
                .forEach(listenerMob -> {
                    if (listenerMob.hasLineOfSight(player)) {
                        EntityHelper.makeMobRemember(listenerMob, player);
                    }
                });
    }

    public static void projectileImpactBehavior(ProjectileImpactEvent event) {
        if (event.getProjectile().getOwner() instanceof Player) {
            Entity target = event.getProjectile();
            AABB searchBox = REUSABLE_AABB.move(target.getX(), target.getY(), target.getZ()).inflate(IMPACT_RADIUS);
            target.level().getEntitiesOfClass(PathfinderMob.class, searchBox)
                    .forEach(listenerMob -> {
                        if (listenerMob.hasLineOfSight(target)) {
                            EntityHelper.makeMobRemember(listenerMob, target);
                        }
                    });
        }
    }

}