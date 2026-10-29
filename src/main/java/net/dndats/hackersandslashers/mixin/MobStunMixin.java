package net.dndats.hackersandslashers.mixin;

import net.dndats.hackersandslashers.impl.combat.mechanics.mobs.ServerMobCombatManager;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
public abstract class MobStunMixin {

    /**
     * Checks if the entity is currently stunned.
     */
    @Unique
    private boolean hns$isStunned() {
        return EntityHelper.isStunned((LivingEntity) (Object) this);
    }

    /**
     * Halts AI execution when the mob is stunned or busy performing an attack sequence.
     */
    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void hns$skipAiWhenStunned(CallbackInfo ci) {
        if (hns$isStunned() || ServerMobCombatManager.isBusy((Mob) (Object) this)) {
            ci.cancel();
        }
    }
}