package net.dndats.hackersandslashers.mixin.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(LivingEntityRenderer.class)
public abstract class PlayerRendererMixin<T extends LivingEntity, M extends EntityModel<T>> {
    @Unique private static final float MIN_STEALTH_DISTANCE = 8.0f;
    @Unique private static final float MAX_STEALTH_DISTANCE = 16.0f;

    @Unique private float hackers_and_slashers$stealthAlpha = 1.0f;

    @Inject(method = "render*",
            at = @At("HEAD"))
    private void hnS_beforeRender(
            T entity,
            float entityYaw,
            float partialTicks,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            CallbackInfo ci
    ) {
        hackers_and_slashers$stealthAlpha = 1.0f;

        LocalPlayer localPlayer = Minecraft.getInstance().player;
        if (localPlayer != null
                && entity instanceof Player
                && entity != localPlayer
                && entity.isCrouching()
                && !localPlayer.isCreative()
                && !localPlayer.isSpectator()) {

            float distance = localPlayer.distanceTo(entity);
            if (distance > MIN_STEALTH_DISTANCE) {
                if (distance >= MAX_STEALTH_DISTANCE) {
                    hackers_and_slashers$stealthAlpha = 0.0f;
                } else {
                    float progress = (distance - MIN_STEALTH_DISTANCE)
                            / (MAX_STEALTH_DISTANCE - MIN_STEALTH_DISTANCE);
                    hackers_and_slashers$stealthAlpha = 1.0f - progress;
                }
            }

            hackers_and_slashers$stealthAlpha = Mth.clamp(hackers_and_slashers$stealthAlpha, 0.0f, 1.0f);
        }
    }

    @ModifyArgs(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"
            )
    )
    private void hnS_modifyRenderArgs(Args args) {
        int alphaPacked = ((int)(hackers_and_slashers$stealthAlpha * 255) & 0xFF) << 24;
        args.set(4, alphaPacked | 0x00FFFFFF);    }
}