package net.dndats.hackersandslashers.impl.combat.mechanics.ai.goals;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.utils.helper.DatapackHelper;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.utils.helper.TargetSelectorHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

public class SearchTargetGoal extends Goal {

    private final Mob mob;
    private Entity target;
    private int precision;

    public SearchTargetGoal(Mob mob) {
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
        if (!DatapackHelper.canMobSearchTarget(mob)
                && DatapackHelper.canMobLookAround(mob)
                && EntityHelper.hasMobPotentialTargets(mob)
                && !TargetSelectorHelper.hasTargets(mob)
        ) {
            EntityHelper.setSearching(mob);
        }

        return EntityHelper.hasMobPotentialTargets(mob)
                && HackersAndSlashers.serverConfig.should_mobs_patrol
                && !HackersAndSlashers.serverConfig.isPatrolBlacklisted(mob)
                && HackersAndSlashers.serverConfig.enable_stealth_system
                && DatapackHelper.canMobSearchTarget(mob)
                && !TargetSelectorHelper.hasTargets(mob)
                && !(target instanceof Player player && player.isCreative());
    }

    @Override
    public boolean isInterruptable() {
        return false;
    }

    @Override
    public void start() {
        this.target = mob.getData(ModDataAttachments.MOB_DATA).getLastPotentialTarget();
        if (target == null) {
            return;
        }

        EntityHelper.setPatrolling(mob);

        BlockPos targetBasePos = target.blockPosition();

        double searchSpeed = 1;
        int precisionOffset = calculateTargetPrecision(target);

        int offsetX = mob.getRandom().nextInt(-precisionOffset, precisionOffset + 1);
        int offsetZ = mob.getRandom().nextInt(-precisionOffset, precisionOffset + 1);

        // TODO: ajustar a lógica para usar accuracy ao invés de score
        Path path = mob.getNavigation().createPath(
                targetBasePos.getX() + offsetX,
                targetBasePos.getY(),
                targetBasePos.getZ() + offsetZ,
                0
        );

        mob.getNavigation().moveTo(path,
                searchSpeed
        );
    }

    @Override
    public void tick() {

        if (target == null) return;
        double distance = EntityHelper.getDistanceBetweenEntities(target, mob);

        Vec3 destination = null;
        if (mob.getNavigation().getPath() != null) {
            destination = Vec3.atLowerCornerOf(mob.getNavigation().getPath().getTarget());
        }

        if (target instanceof Projectile && destination != null) {
            if (mob.hasLineOfSight(target)) mob.getLookControl().setLookAt(destination);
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

        EntityHelper.removeMobPotentialTarget(mob, target);
        EntityHelper.setSearching(mob);
    }

}
