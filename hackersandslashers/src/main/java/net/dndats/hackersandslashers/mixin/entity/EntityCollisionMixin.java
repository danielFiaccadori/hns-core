package net.dndats.hackersandslashers.mixin.entity;

import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityCollisionMixin {
    
    @Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void cancelGrapplePush(Entity other, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        
        if (self instanceof Player player) {
            var data = player.getData(ModDataAttachments.PLAYER_COMBO_DATA);
            if (data.isGrappling() && data.getGrappledTargetId() == other.getId()) {
                ci.cancel();
                return;
            }
        }
        
        if (other instanceof Player otherPlayer) {
            var data = otherPlayer.getData(ModDataAttachments.PLAYER_COMBO_DATA);
            if (data.isGrappling() && data.getGrappledTargetId() == self.getId()) {
                ci.cancel();
                return;
            }
        }
    }
}
