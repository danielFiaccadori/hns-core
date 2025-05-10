package net.dndats.hackersandslashers.api.combat.mechanics.ai.goals;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModData;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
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
        HackersAndSlashers.LOGGER.info("Started searching for {}...", target.getName());
        EntityHelper.setPatrolling(mob);

        if (target != null) {
            double searchSpeed = 1;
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

        if (target == null) return;
        double distance = EntityHelper.getDistanceBetweenEntities(target, mob);

        if (target instanceof Projectile) {
            if (mob.hasLineOfSight(target)) mob.getLookControl().setLookAt(target);
        }

        if (distance > 15) {
            mob.getNavigation().setSpeedModifier(0.90); // Fast speed
        } else if (distance > 5) {
            mob.getNavigation().setSpeedModifier(0.85); // Normal speed
        } else {
            mob.getNavigation().setSpeedModifier(0.8); // Slow speed (sneaking)
        }
    }

    @Override
    public boolean canContinueToUse() {
        return !mob.getNavigation().isDone() && mob.getTarget() == null;
    }

    @Override
    public void stop() {
        targetPos = null;

        EntityHelper.makeMobForget(mob, target);
        EntityHelper.setSearching(mob);
        HackersAndSlashers.LOGGER.info("Mob stopped searching for the player position...");
    }


}
