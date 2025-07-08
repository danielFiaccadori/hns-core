package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.common.data.MobData;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSpawnStaggerParticle;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.AlertState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.FleeSunGoal;
import net.minecraft.world.entity.ai.goal.RestrictSunGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public class EntityHelper {

    private static final String LOST_HEALTH_PERCENT = "lost_health_percent";

    // DynamicTargeting

    public static boolean isBeingTargeted(Player target, LivingEntity source) {
        return source instanceof Mob mob && mob.getTarget() != null && mob.getTarget().is(target);
    }

    // Memory Management

    public static List<Entity> getMobPotentialTargets(Mob mob) {
        return getDetectabilityData(mob).getPotentialTargets();
    }

    public static void clearMobPotentialTargets(Mob mob) {
        getDetectabilityData(mob).clearPotentialTargets();
    }

    public static boolean hasMobPotentialTargets(Mob mob) {
        return getDetectabilityData(mob).hasPotentialTargets();
    }

    public static void addMobPotentialTarget(Mob mob, Entity target) {
        if (DatapackHelper.canMobSearchTarget(mob) || DatapackHelper.canMobLookAround(mob)) {
            getDetectabilityData(mob).addPotentialTarget(target);
        }
    }

    public static void removeMobPotentialTarget(Mob mob, Entity target) {
        getDetectabilityData(mob).forgetPotentialTarget(target);
    }

    // Health Tracking

    public static int getLostHealth(Mob target) {
        return target.getPersistentData().getInt(LOST_HEALTH_PERCENT);
    }

    public static void updateLostHealth(Mob target) {
        CompoundTag nbt = target.getPersistentData();
        float maxHealth = target.getMaxHealth();
        float currentHealth = target.getHealth();
        int lostHealthPercent = (int) ((1 - (currentHealth / maxHealth)) * 100);
        nbt.putInt(LOST_HEALTH_PERCENT, lostHealthPercent);
    }

    // Target Management

    public static void setPatrolling(Mob mob) {
        getDetectabilityData(mob).setPatrolling();
    }

    public static void setSearching(Mob mob) {
        getDetectabilityData(mob).setSearching();
    }

    public static void setIdling(Mob mob) {
        getDetectabilityData(mob).setIdling();
    }

    public static boolean getIsPatrolling(Mob mob) {
        return getDetectabilityData(mob).getAlertState().equals(AlertState.PATROLLING);
    }

    public static boolean getIsSearching(Mob mob) {
        return getDetectabilityData(mob).getAlertState().equals(AlertState.SEARCHING);
    }

    public static boolean getIsPanicking(Mob mob) {
        return mob instanceof AgeableMob ageableMob && ageableMob.isPanicking();
    }

    public static boolean getIsIdling(Mob mob) {
        return getDetectabilityData(mob).getAlertState().equals(AlertState.IDLING);
    }

    // Alert Management

    public static Set<UUID> getTrackedPlayers(Mob mob) {
        return getDetectabilityData(mob).getSightedPlayers().keySet();
    }

    public static void setSightLevel(Player player, Mob mob, double alertLevel) {
        getDetectabilityData(mob).setAlertForPlayer(player, alertLevel);
    }

    public static double getSightLevel(Player player, Mob mob) {
        return getDetectabilityData(mob).getAlertForPlayer(player);
    }

    // Distance Calculation

    public static int getDistanceBetweenEntities(Entity entity1, Entity entity2) {
        if (entity1 == null || entity2 == null) return 0;

        double dx = entity2.getX() - entity1.getX();
        double dy = entity2.getY() - entity1.getY();
        double dz = entity2.getZ() - entity1.getZ();

        return (int) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    // Line of Sight

    public static boolean hasLoS(LivingEntity observed, LivingEntity observer) {
        return observer.hasLineOfSight(observed);
    }

    // Combat Status

    public static boolean isInCombatWithPlayer(Player player, Mob mob) {
        return mob.getTarget() == player;
    }

    // Modifiers

    public static void staggerTarget(Player source, LivingEntity entity, int duration) {
        if (entity == null) {
            throw new IllegalArgumentException("Entity cannot be null.");
        }
        PacketDistributor.sendToPlayersInDimension((ServerLevel) source.level(), new S2C_PacketSpawnStaggerParticle(entity.getId()));
        entity.addEffect(new MobEffectInstance(ModMobEffects.STAGGER, duration, 0, false, false));
    }

    // General

    public static boolean isNocturnalMob(Mob mob) {
        return mob instanceof Monster && mob.goalSelector.getAvailableGoals().stream()
                .anyMatch(wrapper -> {
                    var goal = wrapper.getGoal();
                    return goal instanceof RestrictSunGoal || goal instanceof FleeSunGoal;
                });
    }

    // Helper for ModDataAttachments Access

    private static MobData getDetectabilityData(Mob mob) {
        return mob.getData(ModDataAttachments.MOB_DATA);
    }

}
