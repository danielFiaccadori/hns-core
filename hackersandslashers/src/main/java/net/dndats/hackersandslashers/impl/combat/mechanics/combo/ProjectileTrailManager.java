package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.minecraft.world.entity.projectile.AbstractArrow;
import org.joml.Vector3f;
import net.minecraft.world.item.ItemStack;

public class ProjectileTrailManager {

    public static void tickProjectile(AbstractArrow arrow, ItemStack projectileStack) {
        if (!arrow.level().isClientSide) return;

        // Use velocity to detect grounded arrows since AbstractArrow.inGround is protected
        double velocity = arrow.getDeltaMovement().length();
        if (velocity < 0.1) return;

        float thickness = (float) Math.min(0.5f, velocity * 0.15f);
        long lifetimeMs = (long) Math.min(1200, velocity * 400);

        double damage = arrow.getBaseDamage();
        thickness += (float) (damage * 0.02f);
        thickness = Math.min(thickness, 0.6f);

        Vector3f pos = new Vector3f((float) arrow.getX(), (float) arrow.getY(), (float) arrow.getZ());

        int color = 0xFFFFFF;
        if (projectileStack != null && !projectileStack.isEmpty()) {
            color = WeaponAnalyzerCache.getItemColor(projectileStack);
        }

        ProjectileTrailSystem.recordPoint(arrow.getId(), pos, color, lifetimeMs, thickness);
    }
}
