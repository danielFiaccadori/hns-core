package net.dndats.hackersandslashers.mixin.client;

import net.dndats.hackersandslashers.client.viewport.StealthClientManager;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class LocalPlayerVisibilityMixin {
    @Inject(method = "isInvisible", at = @At("HEAD"), cancellable = true)
    private void HnS$forceVisibilityForShadowForm(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof LocalPlayer player) {
        float alpha = StealthClientManager.getShadowFormIntensity(player.getUUID());
        if (alpha > 0.0f && alpha < 1.0f) {
            // Tell the renderer the player is NOT invisible so it continues rendering hands/items
            cir.setReturnValue(false);
        }
        }
    }
}
