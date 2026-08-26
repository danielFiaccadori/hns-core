package net.dndats.hackersandslashers.mixin.combat;

import net.dndats.hackersandslashers.impl.combat.mechanics.combo.OnHitEffectManager;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class EntityCollisionMixin {

    @Inject(method = "canBeCollidedWith", at = @At("HEAD"), cancellable = true)
    private void onCanBeCollidedWith(CallbackInfoReturnable<Boolean> cir) {
        Entity entity = (Entity) (Object) this;
        
        if (entity instanceof LivingEntity) {
            // Check if any player in the vicinity has the SOLID modifier
            // Since canBeCollidedWith doesn't take the collider as an argument,
            // we have to be careful. In client side, we can check the LocalPlayer.
            if (entity.level().isClientSide) {
                Player player = Minecraft.getInstance().player;
                if (player != null && OnHitEffectManager.getCollisionModifier(player) == OnHitEffectManager.CollisionModifierType.SOLID) {
                    cir.setReturnValue(true);
                }
            } else {
                // On server side, canBeCollidedWith is called when moving.
                // We'll iterate players nearby. If a nearby player is SOLID, we return true.
                // Note: this is a bit hacky, but canBeCollidedWith is global for all entities.
                for (Player player : entity.level().players()) {
                    if (player.distanceToSqr(entity) < 16.0 && OnHitEffectManager.getCollisionModifier(player) == OnHitEffectManager.CollisionModifierType.SOLID) {
                        cir.setReturnValue(true);
                        return;
                    }
                }
            }
        }
    }
}
