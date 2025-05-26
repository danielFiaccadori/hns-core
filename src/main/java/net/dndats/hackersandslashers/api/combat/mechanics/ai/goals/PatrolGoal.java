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
    private int precision;

    public PatrolGoal(Mob mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    private int calculateTargetPrecision(Entity entity) {
        if (entity instanceof Player player) {
            double visibilityLevel = PlayerHelper.getVisibilityLevel(player);
            if (!mob.hasLineOfSight(player)) {
                precision += 2;
            }

            if (visibilityLevel < 30) {
                precision += 1;
            }
        } else if (target instanceof Projectile projectile) {
            Entity owner = projectile.getOwner();
            if (owner instanceof Player player) {
                double visibility = PlayerHelper.getVisibilityLevel(player);

                if (!mob.hasLineOfSight(projectile)) {
                    precision += 1;
                }

                if (visibility < 10) {
                    precision += 2;
                }
            } else {
                precision += 4;
            }
        } else {
            precision += 5;
        }

        return Math.min(Math.max(precision, 1), 16);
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
        EntityHelper.setPatrolling(mob);

        if (target != null) {
            double searchSpeed = 1;
            int precisionOffset = calculateTargetPrecision(target);

            HackersAndSlashers.LOGGER.info("A mob started investigating for {} with precision {}", target.getName().getString(), precision);

            BlockPos targetBasePos = (target instanceof Projectile projectile && projectile.getOwner() instanceof Player player)
                    ? player.blockPosition()
                    : target.blockPosition();

            int offsetX = mob.getRandom().nextInt(-precisionOffset, precisionOffset + 1);
            int offsetZ = mob.getRandom().nextInt(-precisionOffset, precisionOffset + 1);

            mob.getNavigation().moveTo(
                    targetBasePos.getX() + offsetX,
                    targetBasePos.getY(),
                    targetBasePos.getZ() + offsetZ,
                    searchSpeed
            );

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
        precision = 0;

        EntityHelper.makeMobForget(mob, target);
        EntityHelper.setSearching(mob);
    }


}
