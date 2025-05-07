package net.dndats.hackersandslashers.api.combat.mechanics.ai.goals;

import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

public class IdleLookAroundGoal extends Goal {

    private final Mob mob;

    private int duration;
    private int ticksPassed;

    public IdleLookAroundGoal(Mob mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.LOOK, Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return EntityHelper.getIsLookingAround(mob)
                && !EntityHelper.hasMobMemories(mob)
                && !EntityHelper.getIsPatrolling(mob);
    }

    @Override
    public void start() {
        this.duration = 40 + mob.getRandom().nextInt(100);
        this.ticksPassed = 0;
    }

    @Override
    public boolean canContinueToUse() {
        return ticksPassed < duration
                && EntityHelper.getIsLookingAround(mob)
                && !EntityHelper.getIsPatrolling(mob)
                && mob.getTarget() == null;
    }

    @Override
    public void tick() {
        ticksPassed++;

        int phase = (ticksPassed / 40) % 4;

        float lookOffset = phase
                == 0 ? 45.0F + mob.getRandom().nextInt(0, 180)
                : -45.0F - mob.getRandom().nextInt(0, 180);

        float targetYaw = mob.getYRot() + lookOffset;

        mob.setYHeadRot(Mth.approachDegrees(mob.getYHeadRot(), targetYaw, 10.0F));
        mob.yBodyRot = mob.getYHeadRot();
    }

    @Override
    public void stop() {
        EntityHelper.setIsLookingAround(mob, false);
    }

    @Override
    public boolean isInterruptable() {
        return true;
    }

}