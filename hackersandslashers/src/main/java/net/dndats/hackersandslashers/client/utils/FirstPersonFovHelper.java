package net.dndats.hackersandslashers.client.utils;

import com.mojang.blaze3d.systems.RenderSystem;
import com.zigythebird.playeranim.accessors.IAnimatedPlayer;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

@OnlyIn(Dist.CLIENT)
public final class FirstPersonFovHelper {

    private FirstPersonFovHelper() {}

    public static double getTargetAnimationFov() {
        return ClientConfig.FIRST_PERSON_ANIMATION_FOV.get();
    }

    public static boolean isCustomFpAnimationFovActive(@Nullable Minecraft mc) {
        if (mc == null || mc.player == null || ShaderHelper.isShadowPass()) {
            return false;
        }
        if (!mc.options.getCameraType().isFirstPerson()) {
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

    public static boolean shouldApplyEntityPassFov(@Nullable Entity entity) {
        if (entity == null || ShaderHelper.isShadowPass()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        return FirstPersonMode.isFirstPersonPass()
                && entity == mc.player
                && mc.options.getCameraType().isFirstPerson();
    }

    public static Matrix4f pushProjection(Minecraft mc, double fov, float zScale) {
        Matrix4f saved = new Matrix4f(RenderSystem.getProjectionMatrix());
        applyProjection(mc, fov, zScale);
        return saved;
    }

    public static void applyProjection(Minecraft mc, double fov, float zScale) {
        Matrix4f target = mc.gameRenderer.getProjectionMatrix(fov);
        if (zScale != 1.0f) {
            target = new Matrix4f().scale(1.0f, 1.0f, zScale).mul(target);
        }
        mc.gameRenderer.resetProjectionMatrix(target);
    }

    public static void popProjection(Minecraft mc, @Nullable Matrix4f savedProjection) {
        if (savedProjection != null) {
            mc.gameRenderer.resetProjectionMatrix(savedProjection);
        }
    }

    public static void flushBufferSource(@Nullable MultiBufferSource buffer) {
        if (buffer instanceof MultiBufferSource.BufferSource bufferSource) {
            bufferSource.endBatch();
        } else {
            Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
        }
    }
}
