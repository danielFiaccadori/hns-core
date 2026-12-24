package net.dndats.hackersandslashers.mixin.combat;

import net.dndats.hackersandslashers.impl.combat.mechanics.combo.OnHitEffectManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.world.entity.LivingEntity;

@Mixin(Player.class)
public class PlayerCollisionMixin {

    @Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
    private void onIsPushable(CallbackInfoReturnable<Boolean> cir) {
        Player player = (Player) (Object) this;
        if (OnHitEffectManager.getCollisionModifier(player) == OnHitEffectManager.CollisionModifierType.GHOST) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void onPush(Entity entity, CallbackInfo ci) {
        Player player = (Player) (Object) this;
        OnHitEffectManager.CollisionModifierType type = OnHitEffectManager.getCollisionModifier(player);
        
        if (type == OnHitEffectManager.CollisionModifierType.GHOST) {
            ci.cancel();
        } else if (type == OnHitEffectManager.CollisionModifierType.SOLID && entity instanceof LivingEntity) {
            // Se for solid, e colidir (empurrar) uma entidade, ele deve parar o impulso do dash!
            player.setDeltaMovement(0, player.getDeltaMovement().y, 0);
            player.hasImpulse = true;
            OnHitEffectManager.clearCollisionModifier(player); // Clear to prevent repeated stopping
        }
    }
}
