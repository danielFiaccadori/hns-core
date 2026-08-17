package net.dndats.hackersandslashers.impl.combat.mechanics.ai.goals;
import net.dndats.hackersandslashers.config.ServerConfig;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.AlertState;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.SuspicionEntry;
import net.dndats.hackersandslashers.utils.helper.DatapackHelper;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.TargetSelectorHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Tuple;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.pathfinder.Path;

import java.util.EnumSet;
import java.util.UUID;

public class InvestigateSuspiciousActionGoal extends Goal {

    private final Mob mob;
    private Tuple<UUID, SuspicionEntry> currentInvestigatingEntry;

    private Phase currentPhase;
    private int lookTicks;

    private enum Phase {
        LOOKING,
        MOVING
    }

    public InvestigateSuspiciousActionGoal(Mob mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (net.dndats.hackersandslashers.utils.helper.StealthHelper.isAbsoluteStealthPlayerNearby(mob, 5.0)) return false;

        return EntityHelper.hasSuspicionEntries(mob)
                && ServerConfig.ENABLE_STEALTH_SYSTEM.get()
                && DatapackHelper.canMobSearchTarget(mob)
                && !TargetSelectorHelper.hasTargets(mob);
    }

    @Override
    public boolean isInterruptable() {
        return true;
    }

    @Override
    public void start() {
        EntityHelper.setAlertState(mob, AlertState.INVESTIGATING);

        this.currentInvestigatingEntry = EntityHelper.getPrioritizedSuspicionEntry(mob);
        if (this.currentInvestigatingEntry == null) {
            return;
        }

        EntityHelper.setInvestigating(mob);

        this.currentPhase = Phase.LOOKING;
        this.lookTicks = EntityHelper.getPatience(mob) > 50 ?
                (int) (EntityHelper.getPatience(mob) / 10 + this.mob.getRandom().nextInt(20)) : 0;

        if (EntityHelper.getPatience(mob) > 50) mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (currentInvestigatingEntry == null) return;

        BlockPos targetPos = this.currentInvestigatingEntry.getB().suspiciousPosition();

        Path path = this.mob.getNavigation().createPath(targetPos, 0);

        Tuple<UUID, SuspicionEntry> highestPriority = EntityHelper.getPrioritizedSuspicionEntry(mob);
        if (highestPriority != null && !highestPriority.getA().equals(this.currentInvestigatingEntry.getA())) {
            this.start();
            return;
        }

        if (this.currentPhase == Phase.LOOKING) {
            double y = EntityHelper.hasLoS(targetPos, mob) ? targetPos.getY() : mob.getLookControl().getWantedY();
            this.mob.getLookControl().setLookAt(targetPos.getX(), y, targetPos.getZ());
            this.lookTicks--;

            if (this.lookTicks <= 0) {
                this.currentPhase = Phase.MOVING;
                this.mob.getNavigation().moveTo(path, 1.0);
            }
        } else {
            if (path != null) {
                if (EntityHelper.getPatience(mob) > 70) {
                    mob.getNavigation().setSpeedModifier(0.7);
                } else {
                    mob.setAggressive(true);
                }
            }

        }

    }

    @Override
    public boolean canContinueToUse() {
        if (net.dndats.hackersandslashers.utils.helper.StealthHelper.isAbsoluteStealthPlayerNearby(mob, 5.0)) return false;

        if (this.mob.getTarget() != null || this.currentInvestigatingEntry == null) {
            return false;
        }

        if (this.currentPhase == Phase.LOOKING) {
            return true;
        }

        return !this.mob.getNavigation().isDone();
    }

    @Override
    public void stop() {
        if (this.currentInvestigatingEntry != null) {
            EntityHelper.removeSuspicionEntry(mob, this.currentInvestigatingEntry.getA());
        }

        mob.setAggressive(false);

        this.currentPhase = null;

        this.lookTicks = 0;

        EntityHelper.setAlertState(mob, AlertState.SEARCHING);
    }

}
