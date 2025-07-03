package net.dndats.hackersandslashers.mixin.entity;

import net.dndats.hackersandslashers.client.viewport.StealthOMeterManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
public abstract class PlayerRendererMixin<T extends LivingEntity, M extends EntityModel<T>> {

    // Removes stealthed nametags
    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("RETURN"), cancellable = true)
    private void HnS$hideNametagWhenStealthed(T entity, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue()) {
            return;
        }

        if (entity instanceof Player targetPlayer) {
            LocalPlayer localPlayer = Minecraft.getInstance().player;
            if (localPlayer == null || localPlayer == targetPlayer) {
                return;
            }

            float visibility = StealthOMeterManager.getAlpha(targetPlayer.getUUID());

            if (visibility < 1.0f) {
                cir.setReturnValue(false);
            }
        }
    }

    // Cancels the shadow rendering while stealthed
    @Inject(method = "getShadowRadius(Lnet/minecraft/world/entity/LivingEntity;)F", at = @At("HEAD"), cancellable = true)
    private void HnS$setShadowInvisibleWhileStealthed(T entity, CallbackInfoReturnable<Float> cir) {
        if (entity instanceof Player player) {
            float currentAlpha = StealthOMeterManager.getAlpha(player.getUUID());

            if (currentAlpha < 1.0f) {
                cir.setReturnValue(0f);
            }
        }
    }

}