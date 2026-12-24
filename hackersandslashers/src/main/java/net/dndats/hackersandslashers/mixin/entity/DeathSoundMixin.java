package net.dndats.hackersandslashers.mixin.entity;

import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class DeathSoundMixin {

    @Inject(
            method = "makeSound",
            at = @At("HEAD"),
            cancellable = true
    )
    private void HnS$cancelMakeSound(SoundEvent sound, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;

        if (self.getPersistentData().getBoolean("was_assassinated")) {
            ci.cancel();
        }
    }

    @Inject(
            method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/LivingEntity;actuallyHurt(Lnet/minecraft/world/damagesource/DamageSource;F)V",
                    shift = At.Shift.AFTER
            )
    )
    private void HnS$onAfterDamageIsDealt(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (source.getEntity() instanceof Player player && self instanceof Mob mob) {

                boolean isLethal = amount >= mob.getMaxHealth();

            if (mob.isDeadOrDying()
                    && isLethal
                    && mob.getLastAttacker() != player
                    && EntityHelper.getSightLevel(player, mob) < 60) {
                mob.getPersistentData().putBoolean("was_assassinated", true);
            }
        }
    }

}
