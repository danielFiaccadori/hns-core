package net.dndats.hackersandslashers.api.combat.mechanics.ai.goals;

import net.dndats.hackersandslashers.common.setup.ModData;
import net.dndats.hackersandslashers.utils.EntityHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;

public class MobSearchTargetGoal extends Goal {

    private final PathfinderMob mob;
    private Player target;
    private BlockPos targetPos;
    private double searchSpeed = 1;

    public MobSearchTargetGoal(PathfinderMob mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return (mob.hasData(ModData.MOB_DETECTABILITY) && EntityHelper.hasMobMemories(mob) && !EntityHelper.isAlert(mob))
                || (EntityHelper.getAlertLevel(mob) > 60 && mob.getRandom().nextBoolean());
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
            double offsetX = mob.getRandom().nextInt(-3, 3);
            double offsetZ = mob.getRandom().nextInt(-3, 3);
            mob.getNavigation().moveTo(targetPos.getX() + offsetX, targetPos.getY(), targetPos.getZ() + offsetZ, searchSpeed);
        }

    }

    @Override
    public void tick() {
        if (EntityHelper.getDistanceBetweenEntities(target, mob) < 5 || !EntityHelper.doMobRemember(mob, target)) {
            mob.getNavigation().setSpeedModifier(0.75);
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
    }

}
