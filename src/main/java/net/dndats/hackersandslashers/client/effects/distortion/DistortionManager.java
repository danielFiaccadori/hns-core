package net.dndats.hackersandslashers.client.effects.distortion;

import net.dndats.hackersandslashers.client.utils.DistortionFrameBufferHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Unified Client-Side Distortion Manager.
 *
 * Coordinates and renders modular screen-space and post-processing distortion effects.
 * Manages effect lifecycles polymorphically and batches framebuffer screen capture
 * to execute only once per frame when any distortion effect is active.
 */
@OnlyIn(Dist.CLIENT)
public class DistortionManager {

    private static final List<IDistortionEffect> ACTIVE_EFFECTS = new ArrayList<>();

    /**
     * Registers a new distortion effect to the active processing pipeline.
     */
    public static void addEffect(IDistortionEffect effect) {
        if (effect != null && !effect.isFinished()) {
            ACTIVE_EFFECTS.add(effect);
        }
    }

    /**
     * Triggers a hitstop directional motion blur distortion if player is moving.
     *
     * @param player The local client player.
     * @param target The struck entity (or null).
     * @param ticks  Duration of the hitstop in ticks.
     */
    public static void triggerHitStopBlur(Player player, @Nullable Entity target, int ticks) {
        if (player == null || ticks <= 0) return;

        Vec3 velocity = player.getDeltaMovement();
        if (velocity.length() < 0.04) {
            return;
        }

        // Replace any existing hitstop blur to prevent stacking duplicate motion vectors
        clearType(DistortionType.HITSTOP_MOTION_BLUR);

        addEffect(new HitStopMotionBlurDistortion(player, target, ticks));
    }

    /**
     * Updates active distortion effects and prunes finished instances.
     * Invoked once per client tick.
     */
    public static void tick() {
        if (ACTIVE_EFFECTS.isEmpty()) return;

        for (IDistortionEffect effect : ACTIVE_EFFECTS) {
            effect.tick();
        }

        ACTIVE_EFFECTS.removeIf(IDistortionEffect::isFinished);
    }

    /**
     * Renders all active distortion effects at AFTER_LEVEL.
     * Captures the color buffer once for the entire batch.
     */
    public static void render(RenderLevelStageEvent event) {
        if (ACTIVE_EFFECTS.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        // Capture scene once for all distortion effects active this frame
        DistortionFrameBufferHelper.captureScreen(mc.getMainRenderTarget());
        int capturedTexId = DistortionFrameBufferHelper.getCapturedTextureId();
        if (capturedTexId <= 0) return;

        for (IDistortionEffect effect : ACTIVE_EFFECTS) {
            if (!effect.isFinished()) {
                effect.render(event, capturedTexId);
            }
        }
    }

    /**
     * Checks if any distortion effect is currently active.
     */
    public static boolean hasActiveDistortions() {
        return !ACTIVE_EFFECTS.isEmpty();
    }

    /**
     * Clears all active effects matching the specified type.
     */
    public static void clearType(DistortionType type) {
        ACTIVE_EFFECTS.removeIf(effect -> effect.getType() == type);
    }

    /**
     * Clears all active distortion effects immediately.
     */
    public static void clearAll() {
        ACTIVE_EFFECTS.clear();
    }
}
