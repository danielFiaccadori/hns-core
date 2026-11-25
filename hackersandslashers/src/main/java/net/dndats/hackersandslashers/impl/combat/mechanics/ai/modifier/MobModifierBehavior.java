package net.dndats.hackersandslashers.impl.combat.mechanics.ai.modifier;

import net.dndats.hackersandslashers.utils.helper.DatapackHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

public class MobModifierBehavior {

    public static void redirectProjectileStrength(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof Projectile projectile) {
            if (!(projectile.getOwner() instanceof Mob mob)) {
                return;
            }

            if (!(mob.getTarget() instanceof Player)) {
                return;
            }

            if (DatapackHelper.hasModifier(mob, "MARKSMAN")) {
                Vec3 currentVelocity = projectile.getDeltaMovement();
                double distance = mob.distanceTo(mob.getTarget());

                double effectiveRange = DatapackHelper.getMobVisionRange(mob);

                double minPower = 1.0;
                double maxPower = 2.0;

                float ratio = (float) Mth.clamp(distance / effectiveRange, 0.0, 1.0);
                double requiredPower = Mth.lerp(ratio, minPower, maxPower);

                Vec3 newVelocity = currentVelocity.normalize().scale(requiredPower);
                projectile.setDeltaMovement(newVelocity);
            }
        }
    }

}
