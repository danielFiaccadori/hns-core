package net.dndats.hackersandslashers.mixin;

import net.dndats.hackersandslashers.impl.combat.mechanics.mobs.ServerMobCombatManager;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BodyRotationControl.class)
public abstract class BodyRotationControlMixin {

    @Final
    @Shadow
    private Mob mob;

    /**
     * Prevents client-side body rotation updates while the mob is locked by root rotation or active animation timelines.
     */
    @Inject(method = "clientTick()V", at = @At("HEAD"), cancellable = true)
    private void HnS$onClientTick(CallbackInfo ci) {
        if (ServerMobCombatManager.isMobUsingRootRotation(mob)) {
            ci.cancel();
        } else if (mob.getPersistentData().getBoolean("HnS_RootRotating")) {
            ci.cancel();
        }
    }
}
