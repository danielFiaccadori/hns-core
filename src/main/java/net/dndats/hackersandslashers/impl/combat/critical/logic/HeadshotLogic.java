package net.dndats.hackersandslashers.impl.combat.critical.logic;
import net.dndats.hackersandslashers.config.ServerConfig;

import net.dndats.hackersandslashers.assets.AbstractCriticalHit;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

public class HeadshotLogic extends AbstractCriticalHit {

    /**
     * When created in main class, specify the amount of damage that this critical hit does.
     */

    public HeadshotLogic() {
    }

    /**
     * Verifies if the headshot can be applied based on the position of the projectile related to the eye height of the entity.
     *
     * @param directSourceEntity (important) the PROJECTILE attempting the headshot.
     * @param target             The target entity.
     * @return True if the headshot can be applied, false otherwise.
     */

    @Override
    public boolean canBeApplied(Entity directSourceEntity, LivingEntity target) {
        if (!(directSourceEntity instanceof Projectile projectile)) {
            return false;
        }

        AABB headBox = getHeadshotBox(target);
        AABB projectileBox = projectile.getBoundingBox().inflate(-0.5);

        return headBox.intersects(projectileBox);
    }

    public static AABB getHeadshotBox(LivingEntity target) {
        float headWidthPercent = 0.25F;
        float headHeightPercent = 0.5F;

        float headWidth = target.getBbWidth() * headWidthPercent + 3;
        float headHeight = target.getBbHeight() * headHeightPercent;

        double headMinX = target.getX() - (headWidth / 2.0D);
        double headMaxX = target.getX() + (headWidth / 2.0D);
        double headMinZ = target.getZ() - (headWidth / 2.0D);
        double headMaxZ = target.getZ() + (headWidth / 2.0D);

        double headMinY = target.getBoundingBox().maxY - headHeight + 0.5;
        double headMaxY = target.getBoundingBox().maxY + 2;

        AABB headshotHitbox = new AABB(headMinX, headMinY, headMinZ, headMaxX, headMaxY, headMaxZ);

        return headshotHitbox.move(0, 0.3D, 0);
    }

    @Override
    public float getAdditionalModifiers(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof Player player) {
            return (PlayerHelper.getHeadshotFactorAugment(player));
        }
        return 0;
    }

    @Override
    public void applyOnHitFunction(LivingIncomingDamageEvent event) {

    }

    @Override
    public boolean isActive() {
        return ServerConfig.ENABLE_HEADSHOT.get();
    }

}
