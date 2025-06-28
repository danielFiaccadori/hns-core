package net.dndats.hackersandslashers.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
public class MobMixin {

    @Inject(method = "lookAt(Lnet/minecraft/world/entity/Entity;FF)V", at = @At("HEAD"), cancellable = true)
    public void HnS$onLookAt(Entity entity, float maxYRotIncrease, float maxXRotIncrease, CallbackInfo ci) {
//        if (entity instanceof Player player) {
//            Mob mobInstance = (Mob)(Object)this;
//
//            if (EntityHelper.getSightLevel(player, mobInstance) < 40) {
//                player.sendSystemMessage(Component.literal("Cancelling look :D"));
//                ci.cancel();
//            }
//        }
    }

}
