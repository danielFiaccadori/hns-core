package net.dndats.hackersandslashers.api.combat.mechanics.ai.goals;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModData;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

public class PatrolGoal extends Goal {

    private final PathfinderMob mob;
    private Entity target;
    private BlockPos targetPos;
    private double searchSpeed = 1;

    public PatrolGoal(PathfinderMob mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return EntityHelper.hasMobMemories(mob)
                && HackersAndSlashers.serverConfig.should_mobs_patrol
                && !HackersAndSlashers.serverConfig.isPatrolBlacklisted(mob);
    }

    @Override
    public boolean isInterruptable() {
        return false;
    }

    @Override
    public void start() {

        this.target = mob.getData(ModData.MOB_DETECTABILITY).getLastMemory();
        if (target != null) {
            targetPos = target.blockPosition();
            double offsetX = mob.getRandom().nextInt(-2, 2);
            double offsetZ = mob.getRandom().nextInt(-2, 2);
            EntityHelper.setIsPatrolling(mob, true);
            mob.getNavigation().moveTo(targetPos.getX() + offsetX, targetPos.getY(), targetPos.getZ() + offsetZ, searchSpeed);
        }

    }

    @Override
    public void tick() {
        double distance = EntityHelper.getDistanceBetweenEntities(target, mob);

        if (mob.hasLineOfSight(target)) mob.getLookControl().setLookAt(target);

        if (distance > 15) {
            mob.getNavigation().setSpeedModifier(0.8); // Fast speed
        } else if (distance > 5) {
            mob.getNavigation().setSpeedModifier(0.75); // Normal speed
        } else {
            mob.getNavigation().setSpeedModifier(0.7); // Slow speed (sneaking)
        }
    }

    @Override
    public boolean canContinueToUse() {
        return !EntityHelper.isAlert(mob) && mob.getNavigation().isInProgress();
    }

    @Override
    public void stop() {
        targetPos = null;
        EntityHelper.clearMobMemories(mob);
        EntityHelper.setIsPatrolling(mob, false);
    }

}
