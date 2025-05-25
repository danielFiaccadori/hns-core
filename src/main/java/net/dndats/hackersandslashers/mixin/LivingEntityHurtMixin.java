package net.dndats.hackersandslashers.mixin;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class LivingEntityHurtMixin {

    @Inject(method = "hurt", at = @At("HEAD"))
    private void hackersAndSlashers$logHurt(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        Entity attacker = source.getEntity();
        Entity direct = source.getDirectEntity();

//        HackersAndSlashers.LOGGER.info("[HURT] {} is about to take {} damage from {} (direct: {}, type: {})",
//                self.getName().getString(),
//                amount,
//                attacker != null ? attacker.getName().getString() : "null",
//                direct != null ? direct.getName().getString() : "null",
//                source.getMsgId()
//        );
    }
}