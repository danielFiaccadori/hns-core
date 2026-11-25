package net.dndats.hackersandslashers.mixin.client;

import net.dndats.hackersandslashers.client.utils.FirstPersonFovHelper;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Applies the fixed first-person animation FOV whenever the viewmodel/hand projection queries
 * {@code getFov(..., false)}, ensuring identical framing across vanilla and Iris HandRenderer passes.
 */
@Mixin(GameRenderer.class)
public class GameRendererFovMixin {

    @Inject(
        method = "getFov(Lnet/minecraft/client/Camera;FZ)D",
        at = @At("RETURN"),
        cancellable = true
    )
    private void hackersandslashers$applyFixedViewmodelFov(
            Camera camera,
            float partialTicks,
            boolean useFovSetting,
            CallbackInfoReturnable<Double> cir
    ) {
        if (!useFovSetting && FirstPersonFovHelper.isCustomFpAnimationFovActive(Minecraft.getInstance())) {
            cir.setReturnValue(FirstPersonFovHelper.getTargetAnimationFov());
        }
    }
}
