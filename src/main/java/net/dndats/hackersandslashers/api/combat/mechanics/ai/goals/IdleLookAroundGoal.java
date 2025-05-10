package net.dndats.hackersandslashers.api.combat.mechanics.ai.goals;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

public class IdleLookAroundGoal extends Goal {

    private final Mob mob;

    private int duration;
    private int ticksPassed;
    private int searchAngle;

    public IdleLookAroundGoal(Mob mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.LOOK, Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return EntityHelper.getIsSearching(mob)
                && !EntityHelper.hasMobMemories(mob)
                && mob.getNavigation().isDone();
    }

    @Override
    public void start() {
        HackersAndSlashers.LOGGER.info("Started searching the target...");
        this.duration = 80 + mob.getRandom().nextInt(100);
        this.searchAngle = 45 + mob.getRandom().nextInt(0, 180);
        this.ticksPassed = 0;
    }

    @Override
    public boolean canContinueToUse() {
        return ticksPassed < duration
                && EntityHelper.getIsSearching(mob)
                && mob.getTarget() == null;
    }

    @Override
    public void tick() {
        ticksPassed++;

        int phase = (ticksPassed / 20) % 2;

        float lookOffset = phase == 0 ? searchAngle : -searchAngle;
        float targetYaw = mob.getYRot() + lookOffset;

        double radius = 5.0;
        double radians = Math.toRadians(targetYaw);

        Vec3 start = mob.position().add(0, mob.getEyeHeight(), 0);

        double targetX = start.x + radius * Math.cos(radians);
        double targetZ = start.z + radius * Math.sin(radians);
        Vec3 end = new Vec3(targetX, start.y, targetZ);

        ClipContext context = new ClipContext(
                start,
                end,
                ClipContext.Block.VISUAL,
                ClipContext.Fluid.NONE,
                mob
        );

        BlockHitResult hitResult = mob.level().clip(context);

        boolean canSee = hitResult.getType() == HitResult.Type.MISS;

        if (canSee) {
            mob.setYHeadRot(Mth.approachDegrees(mob.getYHeadRot(), targetYaw, 10.0F));
            mob.yBodyRot = mob.getYHeadRot();
        }
    }


    @Override
    public void stop() {
        HackersAndSlashers.LOGGER.info("Mob don't found nothing.");
        EntityHelper.setIdling(mob);
    }

    @Override
    public boolean isInterruptable() {
        return true;
    }

}