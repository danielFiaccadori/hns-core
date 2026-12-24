package net.dndats.hackersandslashers.mixin.entity;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.item.ItemStack;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ProjectileTrailManager;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(AbstractArrow.class)
public abstract class AbstractArrowMixin {

    @Redirect(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"
            )
    )
    private void hns$disableVanillaCritParticle(Level instance, ParticleOptions particleData, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
        // Suppress vanilla CRIT particle rendering
        if (particleData.getType() == ParticleTypes.CRIT) {
            return;
        }
        instance.addParticle(particleData, x, y, z, xSpeed, ySpeed, zSpeed);
    }

    @Shadow
    protected abstract ItemStack getPickupItem();

    @Inject(method = "tick", at = @At("TAIL"))
    private void hns$tickProjectileTrail(CallbackInfo ci) {
        ItemStack stack = this.getPickupItem();
        ProjectileTrailManager.tickProjectile((AbstractArrow) (Object) this, stack);
    }
}
