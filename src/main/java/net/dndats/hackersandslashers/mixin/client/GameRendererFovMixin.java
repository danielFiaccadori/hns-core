package net.dndats.hackersandslashers.mixin.client;

import com.zigythebird.playeranim.accessors.IAnimatedPlayer;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;


@Mixin(GameRenderer.class)
public class GameRendererFovMixin {

    @ModifyArg(
        method = "renderItemInHand(Lnet/minecraft/client/Camera;FLorg/joml/Matrix4f;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;getProjectionMatrix(D)Lorg/joml/Matrix4f;"
        ),
        index = 0
    )
    private double hackersandslashers$applyFixedViewmodelFov(double originalFov) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.getCameraType().isFirstPerson() && hackersandslashers$isModFpAnimationActive(mc)) {
            return ClientConfig.FIRST_PERSON_ANIMATION_FOV.get();
        }
        return originalFov;
    }

    @Unique
    private static boolean hackersandslashers$isModFpAnimationActive(Minecraft mc) {
        if (mc.player == null) {
            return false;
        }

        if (mc.player instanceof IAnimatedPlayer animPlayer) {
            var manager = animPlayer.playerAnimLib$getAnimManager();
            if (manager != null && manager.getFirstPersonMode() == FirstPersonMode.THIRD_PERSON_MODEL) {
                return true;
            }
        }

        ClientCombatState state = ComboManager.getState(mc.player);
        if (state != null && (state.currentMoveId != null || state.attackSlowdownTicks > 0)) {
            return true;
        }

        return BladeTracker.isEffectivelyAttacking();
    }
}
