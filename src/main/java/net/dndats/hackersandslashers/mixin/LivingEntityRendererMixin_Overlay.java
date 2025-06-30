package net.dndats.hackersandslashers.mixin;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin_Overlay<T extends LivingEntity, M extends EntityModel<T>> {

    // Removes the default red damage flash overlay

    @Inject(method = "getOverlayCoords(Lnet/minecraft/world/entity/LivingEntity;F)I", at = @At("RETURN"), cancellable = true)
    private static void HnS$disableWhiteDamageFlash(LivingEntity livingEntity, float u, CallbackInfoReturnable<Integer> cir) {
        if (livingEntity.hurtTime > 0 || livingEntity.deathTime > 0) {
            HackersAndSlashers.LOGGER.info("Called!");
            cir.setReturnValue(OverlayTexture.pack(OverlayTexture.u(u), 0));
        }
    }

}
