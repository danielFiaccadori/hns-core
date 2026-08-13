package net.dndats.hackersandslashers.mixin.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin<T extends Entity> {

    @Inject(method = "renderNameTag", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", shift = At.Shift.AFTER))
    private void HnS$shiftNametag(T pEntity, Component pDisplayName, PoseStack pMatrixStack, MultiBufferSource pBuffer, int pPackedLight, float pPartialTicks, CallbackInfo ci) {
        if (pEntity instanceof LivingEntity living && living.level().isClientSide() && ClientConfig.ENABLE_HEALTH_BAR.get()) {
            boolean shouldShowBar = !(living instanceof WitherBoss)
                    && !(living instanceof EnderDragon)
                    && (living instanceof Mob || living instanceof Player);

            if (shouldShowBar) {
                pMatrixStack.translate(0.0F, 0.35F, 0.0F);
            }
        }
    }
}
