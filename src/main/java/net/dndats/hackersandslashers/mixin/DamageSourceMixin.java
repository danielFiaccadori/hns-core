package net.dndats.hackersandslashers.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DamageSource.class)
public class DamageSourceMixin {

    @Inject(
            method = "getLocalizedDeathMessage(Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/network/chat/Component;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void onGetLocalizedDeathMessage(LivingEntity victim, CallbackInfoReturnable<Component> cir) {
        if (victim instanceof Player player) {
            if (player.getPersistentData().getBoolean("was_assassinated")) {
                player.getPersistentData().remove("was_assassinated");
                player.getPersistentData().remove("last_sneak_attack_time");
                cir.setReturnValue(Component.translatable("death.attack.hns_assassination", victim.getDisplayName()));
            }
        }
    }

}
