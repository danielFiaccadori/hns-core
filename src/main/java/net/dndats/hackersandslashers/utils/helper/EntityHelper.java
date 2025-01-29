package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.common.data.MobData;
import net.dndats.hackersandslashers.common.setup.ModData;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

public class EntityHelper {

    private static final String LOST_HEALTH_PERCENT = "lost_health_percent";
    private static final int STUN_DURATION_TICKS = 60; // 3 seconds (20 ticks per second)

    // Targeting

    public static boolean isBeingTargeted(Player target, LivingEntity source) {
        return source instanceof Mob mob && mob.getTarget() != null && mob.getTarget().is(target);
    }

    // Memory Management

    public static List<Player> getMobMemories(Mob mob) {
        return getDetectabilityData(mob).getMobMemory();
    }

    public static void clearMobMemories(Mob mob) {
        getDetectabilityData(mob).clearMemory();
    }

    public static boolean hasMobMemories(Mob mob) {
        return getDetectabilityData(mob).hasMemories();
    }

    public static void makeMobRemember(Mob mob, Player player) {
        getDetectabilityData(mob).addOnMemory(player);
    }

    public static void makeMobForget(Mob mob, Player player) {
        getDetectabilityData(mob).forgetMemory(player);
    }

    public static boolean doMobRemember(Mob mob, Player player) {
        return getDetectabilityData(mob).hasOnMemory(player);
    }

    // Health Tracking

    public static int getMobLostHealth(LivingEntity entity) {
        return entity.getPersistentData().getInt(LOST_HEALTH_PERCENT);
    }

    public static void updateLostHealth(LivingEntity entity) {
        CompoundTag nbt = entity.getPersistentData();
        float maxHealth = entity.getMaxHealth();
        float currentHealth = entity.getHealth();
        int lostHealthPercent = (int) ((1 - (currentHealth / maxHealth)) * 100);
        nbt.putInt(LOST_HEALTH_PERCENT, lostHealthPercent);
    }

    // Target Management

    public static void setIsPatrolling(Mob mob, boolean is) {
        getDetectabilityData(mob).setPatrolling(is);
    }

    public static boolean getIsPatrolling(Mob mob) {
        return getDetectabilityData(mob).isPatrolling();
    }

    public static void setCurrentTargetId(Mob mob, Player player) {
        getDetectabilityData(mob).setCurrentTarget(player.getUUID().toString());
    }

    public static void resetCurrentTargetId(Mob mob) {
        getDetectabilityData(mob).setCurrentTarget("");
    }

    public static String getCurrentTargetId(Mob mob) {
        return getDetectabilityData(mob).getCurrentTarget();
    }

    // Alert Management

    public static void setAlert(Mob mob, boolean isAlert) {
        getDetectabilityData(mob).setAlert(isAlert);
    }

    public static boolean isAlert(Mob mob) {
        return getDetectabilityData(mob).isAlert();
    }

    public static void setAlertLevel(Mob mob, int alertLevel) {
        getDetectabilityData(mob).setAlertLevel(alertLevel);
    }

    public static int getAlertLevel(Mob mob) {
        return getDetectabilityData(mob).getAlertLevel();
    }

    // Distance Calculation

    public static int getDistanceBetweenEntities(LivingEntity entity1, LivingEntity entity2) {
        if (entity1 == null || entity2 == null) return 0;

        double dx = entity2.getX() - entity1.getX();
        double dy = entity2.getY() - entity1.getY();
        double dz = entity2.getZ() - entity1.getZ();

        return (int) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    // Line of Sight

    public static boolean canSee(Player player, LivingEntity entity) {
        return entity.hasLineOfSight(player);
    }

    // Combat Status

    public static boolean isInCombatWithPlayer(Player player, LivingEntity entity) {
        return entity.getLastAttacker() == player;
    }

    // Modifiers

    public static void stunTarget(LivingEntity entity) {
        if (entity == null) {
            throw new IllegalArgumentException("Entity cannot be null.");
        }
        entity.addEffect(new MobEffectInstance(ModMobEffects.STUN, STUN_DURATION_TICKS, 1, false, false));
    }

    // Helper for ModData Access

    private static MobData getDetectabilityData(Mob mob) {
        return mob.getData(ModData.MOB_DETECTABILITY);
    }

}
