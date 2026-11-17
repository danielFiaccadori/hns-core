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

/**
 * Centralizes first-person animation FOV detection and projection matrix switching so
 * vanilla rendering and external shader pipelines (e.g. Iris HandRenderer) stay synchronized.
 */
@OnlyIn(Dist.CLIENT)
public final class FirstPersonFovHelper {

    private FirstPersonFovHelper() {}

    /**
     * Returns the configured fixed FOV used for first-person animation and viewmodel passes.
     */
    public static double getTargetAnimationFov() {
        return ClientConfig.FIRST_PERSON_ANIMATION_FOV.get();
    }

    /**
     * Returns whether the mod's first-person animation/viewmodel FOV override should be active
     * for the local player's hand or viewmodel pass.
     */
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

    /**
     * Returns whether entity-pass first-person FOV projection switching should apply for the rendered entity.
     */
    public static boolean shouldApplyEntityPassFov(@Nullable Entity entity) {
        if (entity == null || ShaderHelper.isShadowPass()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        return FirstPersonMode.isFirstPersonPass()
                && entity == mc.player
                && mc.options.getCameraType().isFirstPerson();
    }

    /**
     * Captures the current projection matrix, builds a perspective projection for {@code fov}
     * (optionally scaled along Z for shader hand-depth passes), and applies it to {@link RenderSystem}.
     *
     * @return a copy of the previous projection matrix to restore via {@link #popProjection}.
     */
    public static Matrix4f pushProjection(Minecraft mc, double fov, float zScale) {
        Matrix4f saved = new Matrix4f(RenderSystem.getProjectionMatrix());
        applyProjection(mc, fov, zScale);
        return saved;
    }

    /**
     * Applies a perspective projection for {@code fov} (with optional Z scaling) without saving the prior matrix.
     */
    public static void applyProjection(Minecraft mc, double fov, float zScale) {
        Matrix4f target = mc.gameRenderer.getProjectionMatrix(fov);
        if (zScale != 1.0f) {
            target = new Matrix4f().scale(1.0f, 1.0f, zScale).mul(target);
        }
        mc.gameRenderer.resetProjectionMatrix(target);
    }

    /**
     * Restores a previously saved projection matrix onto {@code GameRenderer}.
     */
    public static void popProjection(Minecraft mc, @Nullable Matrix4f savedProjection) {
        if (savedProjection != null) {
            mc.gameRenderer.resetProjectionMatrix(savedProjection);
        }
    }

    /**
     * Flushes any pending geometry in the provided {@link MultiBufferSource} (or the main buffer source
     * when a non-BufferSource wrapper is used) before or after changing the projection matrix.
     */
    public static void flushBufferSource(@Nullable MultiBufferSource buffer) {
        if (buffer instanceof MultiBufferSource.BufferSource bufferSource) {
            bufferSource.endBatch();
        } else {
            Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
        }
    }
}
