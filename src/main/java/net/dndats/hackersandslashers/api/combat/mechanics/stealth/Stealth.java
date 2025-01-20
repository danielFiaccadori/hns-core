package net.dndats.hackersandslashers.api.combat.mechanics.stealth;

import net.dndats.hackersandslashers.common.data.MobData;
import net.dndats.hackersandslashers.common.setup.ModData;
import net.dndats.hackersandslashers.utils.EntityHelper;
import net.dndats.hackersandslashers.utils.PlayerHelper;
import net.dndats.hackersandslashers.utils.StealthHelper;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Objects;

public class Stealth {

    /**
     * This method represents the stealth mechanic behavior.
     *
     * @param event: the event responsible by changing the behavior of aware mobs
     */

    public static void stealthBehavior(LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof Mob mob && event.getNewAboutToBeSetTarget() instanceof Player player) {

            /*
                                                   Welcome to the
                                             --{ STEALTH'O METER :D }--

                           This class and methods tries to simulate a detection system for
                           Minecraft's vanilla entities. All methods here represents the behavior
                           of this function.

            */

            // CALCULATE ALERT POINTS AND GET MOBS ALERT LEVEL

            int alertPoints = calculateAlertPoints(player, mob);
            int alertLevel = EntityHelper.getAlertLevel(mob);

            EntityHelper.setCurrentTargetId(mob, player);

            // CANCELS TARGETING FOR MOBS WHO AREN'T AWARE

            if (alertLevel == 0) {
                if (!EntityHelper.isInCombatWithPlayer(player, mob)) {
                    mob.setTarget(null);
                }
            }

            // MANAGES MOB DATA

            if (EntityHelper.canSee(player, mob)) {
                if (alertLevel < 100) {
                    int newAlertLevel = Math.min(100, Math.max(0, alertLevel + alertPoints));
                    EntityHelper.setAlertLevel(mob, newAlertLevel);
                    EntityHelper.setAlert(mob, true);
                }
            } else if (PlayerHelper.isOnBush(player) || PlayerHelper.isAtDarkPlace(player) || !EntityHelper.canSee(player, mob)) {
                if (EntityHelper.getAlertLevel(mob) == 0) {
                    EntityHelper.resetCurrentTargetId(mob);
                }
                EntityHelper.setAlert(mob, false);
            }

            // CANCELS TARGETING FOR MOBS WHO AREN'T AWARE

            if (alertLevel < 100) {
                event.setCanceled(true);
            }

        }
    }

    /**
     * This method calculates the probability of the player being targeted based on its environment.
     * The amount is calculated by points, where the default base score is of 10.
     *
     * @param player : the player in context
     * @param mob: the mob in context
     * @return the amount of points, or "visibility" of the player to the mob in context
     */

    private static int calculateAlertPoints(Player player, Mob mob) {
        int points = 0;
        points -= EntityHelper.getDistanceBetweenEntities(player, mob);
        points -= (int) PlayerHelper.getSneakiness(player);
        points += PlayerHelper.getArmorLevel(player) + PlayerHelper.lightLevel(player);
        points -= PlayerHelper.isAtDarkPlace(player) ? IS_AT_DARK_PLACE : 0;
        points += player.level().isDay() ? DAY_WEIGHT : 0;
        points -= (player.level().isRaining() || player.level().isThundering()) ? RAINING_WEIGHT : 0;
        points += player.isSprinting() ? SPRINTING_WEIGHT : 0;
        points -= player.isCrouching() ? CROUCHING_WEIGHT : 0;
        points -= player.isInvisible() ? IS_INVISIBLE_WEIGHT : 0;
        points -= PlayerHelper.isOnBush(player) ? ON_BUSH_WEIGHT : 0;
        points += PlayerHelper.isMoving(player) ? MOVING_WEIGHT : 0;
        points -= PlayerHelper.isPlayerBehind(mob, player) ? IS_BEHIND_WEIGHT : 0;
        points += EntityHelper.isInCombatWithPlayer(player, mob) ? LAST_ATTACKER_WEIGHT : 0;
        points += StealthHelper.isBeingSeen(player) ? BEING_SEEN_WEIGHT : 0;
        return points;
    }

    // Environment weights (on the right side, what have I done?)
    //TODO -> add a config file for changing stealthiness weights

    private static final int IS_INVISIBLE_WEIGHT = 80; // - (Increased slightly to make invisibility more impactful)
    private static final int ON_BUSH_WEIGHT = 60; // - (Reduced slightly to balance with other cover mechanics)
    private static final int IS_BEHIND_WEIGHT = 70; // - (Kept high but slightly reduce; sneaking behind should be strong but not overpowered)
    private static final int IS_AT_DARK_PLACE = 60; // - (Increased slightly to emphasize the importance of darkness)
    private static final int LAST_ATTACKER_WEIGHT = 40; // + (Lowered slightly to reduce mob persistence on the last attacker)
    private static final int BEING_SEEN_WEIGHT = 40; // + (Lowered to make being seen less punishing in non-critical moments)
    private static final int DAY_WEIGHT = 20; // + (Lowered to avoid making day too disadvantageous)
    private static final int SPRINTING_WEIGHT = 40; // + (Increased to make sprinting riskier)
    private static final int CROUCHING_WEIGHT = 25; // - (Slightly increased crouching's stealth impact)
    private static final int RAINING_WEIGHT = 15; // - (Increased to make weather slightly more impactful)
    private static final int MOVING_WEIGHT = 10; // + (Slightly increased to penalize constant movement more)

    /**
     * This is a method that changes the visibility level data attachment of the player
     * The data attachment is purely used for a visual feedback of the detection overlay, although it needs a server side behavior too
     *
     * @param player: the player in context
     */

    public static void updatePlayerVisibility(Player player) {
        if (player == null) return;
        StealthHelper.mobAlertSetter(player);
        var playerData = player.getData(ModData.VISIBILITY_LEVEL);
        final Vec3 surroundings = new Vec3(player.getX(), player.getY(), player.getZ());
        Mob mostAlertMob = player.level().getEntitiesOfClass(Mob.class, new AABB(surroundings, surroundings).inflate(32))
                .stream()
                .filter(mob -> {
                    MobData data = mob.getData(ModData.MOB_DETECTABILITY);
                    if (mob instanceof AgeableMob) {
                        return data.getAlertLevel() > 0 // <-- Passive mobs contribute if alertLevel > 0
                                && mob.getLastAttacker() == player;
                    } else {
                        return !Objects.equals(data.getCurrentTarget(), "")
                                && data.getCurrentTarget().equals(player.getUUID().toString());
                    }
                })
                .max((mob1, mob2) -> {
                    int alertMob1 = EntityHelper.getAlertLevel(mob1);
                    int alertMob2 = EntityHelper.getAlertLevel(mob2);
                    return Integer.compare(alertMob1, alertMob2);
                }).orElse(null);
        if (mostAlertMob != null) {
            int alertLevel = EntityHelper.getAlertLevel(mostAlertMob);
            int newVisibilityLevel = calculateVisibilityLevel(alertLevel);

            if (PlayerHelper.getVisibilityLevel(player) != newVisibilityLevel) {
                playerData.setVisibilityLevel(newVisibilityLevel);
                playerData.syncData(player);
            }

        } else {
            if (PlayerHelper.getVisibilityLevel(player) != 0) {
                playerData.setVisibilityLevel(0);
                playerData.syncData(player);
            }
        }
    }

    private static int calculateVisibilityLevel(int alertLevel) {
        return (alertLevel / 10) * 10;
    }

    /**
     * This method manages the continuity of alert level to aggressive and passive mobs
     *
     * @param event: the event responsible by managing the alert state
     */

    public static void mobAlert(EntityTickEvent event) {
        if (event.getEntity() instanceof Mob mob) {
            if (!EntityHelper.isAlert(mob)) {
                if (EntityHelper.getAlertLevel(mob) > 0) {
                    EntityHelper.setAlertLevel(mob, EntityHelper.getAlertLevel(mob) - 1);
                }
            }
        } else {
            if (event.getEntity() instanceof AgeableMob ageableMob) {
                if (ageableMob.isPanicking()) {
                    EntityHelper.setAlert(ageableMob, true);
                    EntityHelper.setAlertLevel(ageableMob, 100);
                } else {
                    EntityHelper.setAlert(ageableMob, false);
                    EntityHelper.setAlertLevel(ageableMob, 0);
                }
            }
        }
    }

    /**
     * This method manages what happens with the stealth state when a mob is attacked
     *
     * @param event: the event responsible by managing the alert state
     */

    public static void onHitBehavior(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof Player player && event.getEntity() instanceof Mob mob) {
            if (PlayerHelper.getVisibilityLevel(player) > 40) {
                // If a mob slightly saw the player, then it remember of him
                EntityHelper.makeMobRemember(mob, player);
            }
            if (EntityHelper.getAlertLevel(mob) < 100) {
                EntityHelper.setAlertLevel(mob, EntityHelper.getAlertLevel(mob) + 100);
            }
        } else if (event.getSource().getEntity() instanceof Mob mob && event.getEntity() instanceof Player player) {
            // If a player attacked a mob, then the mob will remember of him too
            EntityHelper.makeMobRemember(mob, player);
        }
    }

}