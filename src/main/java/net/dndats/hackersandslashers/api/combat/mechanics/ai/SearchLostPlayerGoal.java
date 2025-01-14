package net.dndats.hackersandslashers.api.combat.mechanics.ai;

import net.dndats.hackersandslashers.common.setup.ModData;
import net.dndats.hackersandslashers.utils.EntityHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;

public class SearchLostPlayerGoal extends Goal {

    private static final double SEARCH_SPEED = 1;
    private static final int MAX_SEARCH_ATTEMPTS = 5; // Number of random positions to search
    private static final int SEARCH_TIMEOUT_TICKS = 200; // Max time to search (10 seconds at 20 TPS)

    private final Mob mob;
    private final Player target;
    private BlockPos targetPos;
    private int searchAttempts;
    private int searchTimer;

    public SearchLostPlayerGoal(Mob mob, Player target) {
        this.mob = mob;
        this.target = target;
        this.targetPos = target.blockPosition();
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return mob.getNavigation().isDone()
                && !EntityHelper.isMobSearchingPlayer(mob)
                && EntityHelper.doMobRemember(mob, target);
    }

    @Override
    public void start() {
        searchAttempts = 0; // Reset search attempts
        searchTimer = SEARCH_TIMEOUT_TICKS; // Reset the timer
        mob.getData(ModData.MOB_DETECTABILITY).setSearchingTarget(true);
        setNewRandomTargetPosition();
    }

    @Override
    public void tick() {
        if (targetPos != null) {
            mob.getNavigation().moveTo(targetPos.getX() + 0.5, targetPos.getY() + 0.5, targetPos.getZ() + 0.5, SEARCH_SPEED);
        }

        // Decrease the timer each tick
        searchTimer--;

        // Check if the player is in line of sight again
        if (mob.getSensing().hasLineOfSight(target)) {
            stop(); // Stop the search
            return;
        }

        // If the mob reaches the current search position, pick a new one
        if (mob.getNavigation().isDone() && searchAttempts < MAX_SEARCH_ATTEMPTS) {
            setNewRandomTargetPosition();
            searchAttempts++;
        }

        if (searchTimer <= 0 && searchAttempts >= MAX_SEARCH_ATTEMPTS) {
            stop();
        }
    }

    @Override
    public boolean canContinueToUse() {
        // Continue searching as long as there are attempts left and the timer hasn't expired
        return searchAttempts < MAX_SEARCH_ATTEMPTS && searchTimer > 0 && EntityHelper.getAlertLevel(mob) != 100;
    }

    @Override
    public void stop() {
        // Clear the target position and reset navigation when the search ends
        targetPos = null;
        mob.getData(ModData.MOB_DETECTABILITY).setSearchingTarget(false);
        EntityHelper.makeMobForget(mob, target);
        mob.getNavigation().stop();
        // Optionally send a message to the player
    }

    private void setNewRandomTargetPosition() {
        if (target != null) {
            targetPos = target.blockPosition().offset(
                    mob.getRandom().nextInt(10) - 5,
                    0,
                    mob.getRandom().nextInt(10) - 5);
        }
    }

}
