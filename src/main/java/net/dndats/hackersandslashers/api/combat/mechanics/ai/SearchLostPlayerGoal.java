package net.dndats.hackersandslashers.api.combat.mechanics.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;

public class SearchLostPlayerGoal extends Goal {

    private static final double SEARCH_SPEED = 1.0;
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
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        // Only start searching if the mob's navigation is done and the player is out of sight
        return mob.getNavigation().isDone() && !mob.getSensing().hasLineOfSight(target);
    }

    @Override
    public void start() {
        searchAttempts = 0; // Reset search attempts
        searchTimer = SEARCH_TIMEOUT_TICKS; // Reset the timer
        setNewRandomTargetPosition();
        target.sendSystemMessage(Component.literal("The mob is searching for you!"));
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
            mob.setTarget(target); // Resume targeting the player
            stop(); // Stop the search
            return;
        }

        // If the mob reaches the current search position, pick a new one
        if (mob.getNavigation().isDone() && searchAttempts < MAX_SEARCH_ATTEMPTS) {
            setNewRandomTargetPosition();
            searchAttempts++;
        }
    }

    @Override
    public boolean canContinueToUse() {
        // Continue searching as long as there are attempts left and the timer hasn't expired
        return searchAttempts < MAX_SEARCH_ATTEMPTS && searchTimer > 0 && !mob.getSensing().hasLineOfSight(target);
    }

    @Override
    public void stop() {
        // Clear the target position and reset navigation when the search ends
        targetPos = null;
        mob.getNavigation().stop();

        // Optionally send a message to the player
        target.sendSystemMessage(Component.literal("The mob has given up searching for you."));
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
