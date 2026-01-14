package net.dndats.hackersandslashers.mixin;

import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class CancelVanillaAttackMixin {

    @Unique
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void HnS$cancelAttackIfCooldownLow(CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = (Minecraft) (Object) this;
        LocalPlayer player = mc.player;

        if (player == null) return;

        if (player.getAttackStrengthScale(0F) < 1.0F) {
            cir.setReturnValue(false);
            cir.cancel();
            return;
        }

        if (ComboManager.isNextAttackPowerAttack) {
            ComboManager.powerAttackBehavior();
            ComboManager.isNextAttackPowerAttack = false;
        } else {
            ComboManager.comboBehavior();
        }
    }


}
