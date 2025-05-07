package net.dndats.hackersandslashers.api.combat.mechanics.ai.goals;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModData;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.dndats.hackersandslashers.utils.helper.TargetSelectorHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;

import java.util.EnumSet;

public class PatrolGoal extends Goal {

    private final Mob mob;
    private Entity target;
    private BlockPos targetPos;
    private double searchSpeed = 1;

    public PatrolGoal(Mob mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return EntityHelper.hasMobMemories(mob)
                && HackersAndSlashers.serverConfig.should_mobs_patrol
                && !HackersAndSlashers.serverConfig.isPatrolBlacklisted(mob)
                && HackersAndSlashers.serverConfig.enable_stealth_system;
    }

    @Override
    public boolean isInterruptable() {
        return false;
    }

    @Override
    public void start() {
        this.target = mob.getData(ModData.MOB_DATA).getLastMemory();

        if (target != null) {
            if (target instanceof Projectile projectile && projectile.getOwner() instanceof Player player)  {
                if (PlayerHelper.getVisibilityLevel(player) < 10) {
                    targetPos = target.blockPosition();
                    double offsetX = mob.getRandom().nextInt(-2, 2);
                    double offsetZ = mob.getRandom().nextInt(-2, 2);
                    mob.getNavigation().moveTo(targetPos.getX() + offsetX, targetPos.getY(), targetPos.getZ() + offsetZ, searchSpeed);
                } else {
                    targetPos = player.blockPosition();
                    double offsetX = mob.getRandom().nextInt(-10, 10);
                    double offsetZ = mob.getRandom().nextInt(-10, 10);
                    mob.getNavigation().moveTo(targetPos.getX() + offsetX, targetPos.getY(), targetPos.getZ() + offsetZ, searchSpeed);
                }
            } else {
                targetPos = target.blockPosition();
                double offsetX = mob.getRandom().nextInt(-2, 2);
                double offsetZ = mob.getRandom().nextInt(-2, 2);
                mob.getNavigation().moveTo(targetPos.getX() + offsetX, targetPos.getY(), targetPos.getZ() + offsetZ, searchSpeed);
            }
        }
    }

    @Override
    public void tick() {
        checkForNearbyVisiblePlayers();

        if (target == null) return;
        double distance = EntityHelper.getDistanceBetweenEntities(target, mob);

        if (target instanceof Projectile) {
            if (mob.hasLineOfSight(target)) mob.getLookControl().setLookAt(target);
        }

        if (distance > 15) {
            mob.setAggressive(true);
            mob.getNavigation().setSpeedModifier(0.95); // Fast speed
        } else if (distance > 5) {
            mob.setAggressive(true);
            mob.getNavigation().setSpeedModifier(0.9); // Normal speed
        } else {
            mob.setAggressive(false);
            mob.getNavigation().setSpeedModifier(0.85); // Slow speed (sneaking)
        }

    }

    private void checkForNearbyVisiblePlayers() {
        for (Player player : mob.level().getEntitiesOfClass(Player.class, mob.getBoundingBox().inflate(20))) {
            if (!player.isAlive() || player.isSpectator()) continue;

            double visibility = PlayerHelper.getVisibilityLevel(player);
            if (visibility >= 60) {

                mob.setTarget(player);
                EntityHelper.setCurrentTargetId(mob, player);

                mob.getNavigation().stop();
                EntityHelper.setIsPatrolling(mob, false);
                break;
            }
        }
    }

    @Override
    public boolean canContinueToUse() {
        return mob.getTarget() == null
                && mob.getNavigation().isInProgress();
    }

    @Override
    public void stop() {
        targetPos = null;
        EntityHelper.clearMobMemories(mob);
        EntityHelper.setIsPatrolling(mob, false);
        if (mob.getTarget() == null && mob.isAggressive()) {
            mob.setAggressive(false);
        }
        if (mob.getRandom().nextBoolean()) {
            EntityHelper.setIsLookingAround(mob, true);
        }
    }

}
