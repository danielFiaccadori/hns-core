package net.dndats.hackersandslashers.mixin;
import net.dndats.hackersandslashers.config.ClientConfig;

import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<T extends LivingEntity, M extends EntityModel<T>> {

    // Removes the default red damage flash overlay

    @Inject(method = "getOverlayCoords(Lnet/minecraft/world/entity/LivingEntity;F)I", at = @At("RETURN"), cancellable = true)
    private static void HnS$disableWhiteDamageFlash(LivingEntity livingEntity, float u, CallbackInfoReturnable<Integer> cir) {
        if (ClientConfig.ENABLE_CUSTOM_DAMAGE_FLASH.get()) {
            // Em vez de retornar 0 para o V, retornamos 10 (que é o NO_OVERLAY padrão do Minecraft)
            // Isso desabilita completamente a piscada vermelha no modelo e em todas as camadas (como a lã da ovelha)
            if (livingEntity.hurtTime > 0 || livingEntity.deathTime > 0) {
                cir.setReturnValue(OverlayTexture.pack(OverlayTexture.u(u), 10));
            }
        }
    }

    @ModifyArgs(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"
            )
    )
    private void HnS$modifyRenderOverlay(Args args) {
        if (ClientConfig.ENABLE_CUSTOM_DAMAGE_FLASH.get()) {
            args.set(3, OverlayTexture.NO_OVERLAY);
            args.set(4, -1);
        }
    }

}
