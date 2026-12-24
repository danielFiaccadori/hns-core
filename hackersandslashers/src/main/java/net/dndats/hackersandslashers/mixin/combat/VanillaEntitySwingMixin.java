package net.dndats.hackersandslashers.mixin.combat;

import net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker;
import net.dndats.hackersandslashers.impl.combat.mechanics.unarmed.UnarmedCombatManager;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.Minecraft;

@Mixin(LivingEntity.class)
public class VanillaEntitySwingMixin {

    @Inject(method = "swing(Lnet/minecraft/world/InteractionHand;Z)V", at = @At("HEAD"), cancellable = true)
    private void hns$cancelVanillaSwingAnimation(InteractionHand hand, boolean updateSelf, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof Player player)) {
            return;
        }

        if (player == Minecraft.getInstance().player) {
            if (UnarmedCombatManager.consumeVanillaSwingSuppression(player)) {
                ci.cancel();
                return;
            }
            if (PlayerHelper.lastComboStep(player) != null && BladeTracker.isEffectivelyAttacking()) {
                ci.cancel();
            }
        }
    }
}
