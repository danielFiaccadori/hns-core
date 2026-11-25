package net.dndats.hackersandslashers.impl.combat.mechanics.ai.goals;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

public class CheckSurroundingsGoal extends Goal {

    private final PathfinderMob mob;
    private final double speedModifier;
    private long nextUseTime;

    private enum Phase {
        MOVING_TO_DESTINATION,
        RETURNING_TO_POST
    }
    private Phase currentPhase;

    private BlockPos startingPost;
    private BlockPos destination;

    public CheckSurroundingsGoal(PathfinderMob mob, double speedModifier) {
        this.mob = mob;
        this.speedModifier = speedModifier;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (this.mob.getTarget() != null || this.mob.level().getGameTime() < this.nextUseTime) {
            return false;
        }

        if (this.mob.getRandom().nextInt(200) != 0) {
            return false;
        }

        Vec3 randomPos = DefaultRandomPos.getPos(this.mob, 10, 7);
        if (randomPos == null) {
            return false;
        }

        this.destination = BlockPos.containing(randomPos);
        return true;
    }

    @Override
    public void start() {
        mob.level().players().forEach(player -> {
            player.sendSystemMessage(Component.literal("I'm checking my surroudings!"));
        });

        this.startingPost = this.mob.blockPosition();
        this.currentPhase = Phase.MOVING_TO_DESTINATION;

        this.mob.getNavigation().moveTo(this.destination.getX(), this.destination.getY(), this.destination.getZ(), this.speedModifier);
    }

    @Override
    public void tick() {
        if (this.currentPhase == Phase.MOVING_TO_DESTINATION) {
            if (this.mob.getNavigation().isDone()) {
                this.currentPhase = Phase.RETURNING_TO_POST;
                mob.level().players().forEach(player -> {
                    player.sendSystemMessage(Component.literal("I'm returning to post"));
                });                this.mob.getNavigation().moveTo(this.startingPost.getX(), this.startingPost.getY(), this.startingPost.getZ(), this.speedModifier);
            }
        }
        this.mob.getLookControl().setLookAt(this.mob.getNavigation().getTargetPos().getX(), this.mob.getNavigation().getTargetPos().getY(), this.mob.getNavigation().getTargetPos().getZ());
    }

    @Override
    public boolean canContinueToUse() {
        return !this.mob.getNavigation().isDone() && this.mob.getTarget() == null;
    }

    @Override
    public void stop() {
        this.destination = null;
        this.startingPost = null;

        this.nextUseTime = this.mob.level().getGameTime() + (120 + this.mob.getRandom().nextInt(120));

        mob.level().players().forEach(player -> {
            player.sendSystemMessage(Component.literal("Finished checking my surroundings!"));
        });
    }

    @Override
    public boolean isInterruptable() {
        return true;
    }
}
