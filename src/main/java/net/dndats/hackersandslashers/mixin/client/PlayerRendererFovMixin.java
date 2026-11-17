package net.dndats.hackersandslashers.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.dndats.hackersandslashers.client.utils.FirstPersonFovHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Wraps the local player's first-person third-person-model render pass with the configured fixed FOV projection.
 */
@Mixin(value = PlayerRenderer.class, priority = 2050)
public class PlayerRendererFovMixin {

    @Unique
    private Matrix4f hackersandslashers$savedProjectionMatrix;

    @Unique
    private int hackersandslashers$renderDepth = 0;

    @Inject(
        method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
        at = @At("HEAD")
    )
    private void hackersandslashers$applyFixedFovOnFpAnimation(
        AbstractClientPlayer entity,
        float entityYaw,
        float partialTicks,
        PoseStack poseStack,
        MultiBufferSource buffer,
        int packedLight,
        CallbackInfo ci
    ) {
        if (this.hackersandslashers$renderDepth == 0 && FirstPersonFovHelper.shouldApplyEntityPassFov(entity)) {
            FirstPersonFovHelper.flushBufferSource(buffer);
            this.hackersandslashers$savedProjectionMatrix = FirstPersonFovHelper.pushProjection(
                    Minecraft.getInstance(),
                    FirstPersonFovHelper.getTargetAnimationFov(),
                    1.0f
            );
        }
        this.hackersandslashers$renderDepth++;
    }

    @Inject(
        method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
        at = @At("RETURN")
    )
    private void hackersandslashers$restoreProjectionMatrixAfterFpAnimation(
        AbstractClientPlayer entity,
        float entityYaw,
        float partialTicks,
        PoseStack poseStack,
        MultiBufferSource buffer,
        int packedLight,
        CallbackInfo ci
    ) {
        this.hackersandslashers$renderDepth = Math.max(0, this.hackersandslashers$renderDepth - 1);
        if (this.hackersandslashers$renderDepth == 0 && this.hackersandslashers$savedProjectionMatrix != null) {
            FirstPersonFovHelper.flushBufferSource(buffer);
            FirstPersonFovHelper.popProjection(Minecraft.getInstance(), this.hackersandslashers$savedProjectionMatrix);
            this.hackersandslashers$savedProjectionMatrix = null;
        }
    }
}
