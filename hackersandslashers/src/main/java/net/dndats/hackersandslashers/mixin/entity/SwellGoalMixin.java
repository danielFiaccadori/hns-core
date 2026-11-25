package net.dndats.hackersandslashers.mixin.entity;

import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.minecraft.world.entity.ai.goal.SwellGoal;
import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SwellGoal.class)
public class SwellGoalMixin {

    @Shadow private Creeper creeper;

    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void hackersandslashers$onCanUse(CallbackInfoReturnable<Boolean> cir) {
        if (this.creeper.hasEffect(ModMobEffects.STAGGER) || this.creeper.hasEffect(ModMobEffects.FLINCH)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void hackersandslashers$onTick(CallbackInfo ci) {
        if (this.creeper.hasEffect(ModMobEffects.STAGGER) || this.creeper.hasEffect(ModMobEffects.FLINCH)) {
            // Ensures creeper unswells while under stagger/flinch when goal ticks
            this.creeper.setSwellDir(-1);
            ci.cancel();
        }
    }
}
