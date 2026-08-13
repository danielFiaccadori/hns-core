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

    @Inject(method = "setupRotations", at = @At("TAIL"))
    private void HnS$applySmashSquash(T entity, com.mojang.blaze3d.vertex.PoseStack poseStack, float p_115319_, float p_115320_, float p_115321_, float p_115322_, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        net.dndats.hackersandslashers.client.effects.FlashInfo info = net.dndats.hackersandslashers.client.effects.DamageFlashManager.getFlashInfo(entity);
        if (info != null && info.hitType() == net.dndats.hackersandslashers.datapacks.enums.HitType.SMASH && info.squashRatio() > 0) {
            float ratio = info.squashRatio();
            
            if (Math.abs(info.moveDirY()) > Math.max(Math.abs(info.moveDirX()), Math.abs(info.moveDirZ()))) {
                poseStack.scale(1.0f + (ratio * 0.4f), 1.0f - ratio, 1.0f + (ratio * 0.4f));
            } else {
                poseStack.scale(1.0f - (ratio * 0.4f), 1.0f, 1.0f - (ratio * 0.4f));
            }
        }
    }

    @org.spongepowered.asm.mixin.injection.Redirect(method = "setupRotations", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/LivingEntity;deathTime:I"))
    private int HnS$preventDeathRotation(LivingEntity instance) {
        int deathTime = instance.deathTime;
        if (deathTime > 0) {
            net.dndats.hackersandslashers.client.effects.FlashInfo info = net.dndats.hackersandslashers.client.effects.DamageFlashManager.getFlashInfo(instance);
            if (info != null && info.hitType() == net.dndats.hackersandslashers.datapacks.enums.HitType.SMASH && info.isLethal()) {
                boolean isVertical = Math.abs(info.moveDirY()) > Math.max(Math.abs(info.moveDirX()), Math.abs(info.moveDirZ()));
                if (isVertical && instance.getBbHeight() < 1.5f && instance.getBbWidth() < 1.0f) {
                    return 0; 
                }
            }
        }
        return deathTime;
    }
}
