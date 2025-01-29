package net.dndats.hackersandslashers.api.combat.mechanics.stealth;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.MobData;
import net.dndats.hackersandslashers.common.setup.ModData;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.minecraft.network.chat.Component;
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

    private static final int IS_INVISIBLE_WEIGHT = HackersAndSlashers.serverConfig.IS_INVISIBLE_WEIGHT;
    private static final int IS_BEHIND_WEIGHT = HackersAndSlashers.serverConfig.IS_BEHIND_WEIGHT;
    private static final int SPRINTING_WEIGHT = HackersAndSlashers.serverConfig.SPRINTING_WEIGHT;
    private static final int ON_BUSH_WEIGHT = HackersAndSlashers.serverConfig.ON_BUSH_WEIGHT;
    private static final int LAST_ATTACKER_WEIGHT = HackersAndSlashers.serverConfig.LAST_ATTACKER_WEIGHT;
    private static final int BEING_SEEN_WEIGHT = HackersAndSlashers.serverConfig.IN_SIGHT_WEIGHT;
    private static final int CROUCHING_WEIGHT = HackersAndSlashers.serverConfig.CROUCHING_WEIGHT;
    private static final int RAINING_WEIGHT = HackersAndSlashers.serverConfig.RAINING_WEIGHT;
    private static final int MOVING_WEIGHT = HackersAndSlashers.serverConfig.MOVING_WEIGHT;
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

            // CALCULATE ALERT POINTS AND GET MOBS ALERT LEVEL

            int alertPoints = calculateAlertPoints(player, mob);
            int alertLevel = EntityHelper.getAlertLevel(mob);

            EntityHelper.setCurrentTargetId(mob, player);

            // MAKES THE MOB REMEMBER PLAYERS THAT HAVE BEEN SLIGHTLY SEEN

            if (PlayerHelper.getVisibilityLevel(player) > 60) {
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

            if (!HackersAndSlashers.serverConfig.isBlacklisted(mob)) {
                if (EntityHelper.canSee(player, mob)) {
                    if (alertLevel < 100) {
                        int newAlertLevel = Math.min(100, Math.max(0, alertLevel + alertPoints));
                        EntityHelper.setAlertLevel(mob, newAlertLevel);
                        EntityHelper.setAlert(mob, true);
                    }
                } else if (!EntityHelper.canSee(player, mob)) {
                    if (EntityHelper.getAlertLevel(mob) == 0) {
                        EntityHelper.resetCurrentTargetId(mob);
                    }
                    EntityHelper.setAlert(mob, false);
                }

                // CANCELS TARGETING FOR MOBS WHO AREN'T AWARE (before targeting)

                if (alertLevel < 100) {
                    event.setCanceled(true);
                }
            } else {
                if (alertLevel < 100) {
                    EntityHelper.setAlertLevel(mob, 100);
                    EntityHelper.setAlert(mob, true);
                }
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

        // Beneficial scaling
        int negativePoints = 0;
        negativePoints -= EntityHelper.getDistanceBetweenEntities(player, mob);
        negativePoints -= (int) PlayerHelper.getSneakiness(player);
        negativePoints -= (player.level().isRaining() || player.level().isThundering()) ? RAINING_WEIGHT : 0;
        negativePoints -= player.isCrouching() ? CROUCHING_WEIGHT : 0;
        negativePoints -= player.isInvisible() ? IS_INVISIBLE_WEIGHT : 0;
        negativePoints -= PlayerHelper.isOnBush(player) ? ON_BUSH_WEIGHT : 0;
        negativePoints -= PlayerHelper.isPlayerBehind(mob, player) ? IS_BEHIND_WEIGHT : 0;

        // Maleficial scaling
        int positivePoints = 0;
        positivePoints += PlayerHelper.getDynamicLightWeight(player);
        positivePoints += player.isSprinting() ? SPRINTING_WEIGHT : 0;
        positivePoints += PlayerHelper.isMoving(player) ? MOVING_WEIGHT : 0;
        positivePoints += EntityHelper.isInCombatWithPlayer(player, mob) ? LAST_ATTACKER_WEIGHT : 0;
        positivePoints += StealthHelper.isBeingSeen(player) ? BEING_SEEN_WEIGHT : 0;

        float armorPenalty = PlayerHelper.getArmorStealthReductionFactor(player);
        points = (int) ((negativePoints / armorPenalty) + positivePoints);

        player.sendSystemMessage(Component.literal("Now you are " + Math.min(points, 100) + "% visible"));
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
        final Vec3 surroundings = new Vec3(player.getX(), player.getY(), player.getZ());
        Mob mostAlertMob = player.level().getEntitiesOfClass(Mob.class, new AABB(surroundings, surroundings).inflate(32))
                .stream()
                .filter(mob -> {
                    MobData data = mob.getData(ModData.MOB_DETECTABILITY);
                    if (data.getAlertLevel() > 0) {
                        if (mob instanceof AgeableMob) {
                            return mob.getLastAttacker() == player;
                        } else {
                            return !Objects.equals(data.getCurrentTarget(), "")
                                    && data.getCurrentTarget().equals(player.getUUID().toString());
                        }
                    }
                    return false;
                })
                .max((mob1, mob2) -> {
                    int alertMob1 = EntityHelper.getAlertLevel(mob1);
                    int alertMob2 = EntityHelper.getAlertLevel(mob2);
                    return Integer.compare(alertMob1, alertMob2);
                }).orElse(null);
        if (mostAlertMob != null) {
            int alertLevel = EntityHelper.getAlertLevel(mostAlertMob);
            int newVisibilityLevel = calculateVisibilityLevel(alertLevel);
            PlayerHelper.updateVisibilityLevel(player, newVisibilityLevel);

        } else {
            PlayerHelper.updateVisibilityLevel(player, 0);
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
        if (event.getSource().getEntity() instanceof Player && event.getEntity() instanceof Mob mob) {
            if (EntityHelper.getAlertLevel(mob) < 100) {
                EntityHelper.setAlertLevel(mob, EntityHelper.getAlertLevel(mob) + 100);
            }
        }
    }

}