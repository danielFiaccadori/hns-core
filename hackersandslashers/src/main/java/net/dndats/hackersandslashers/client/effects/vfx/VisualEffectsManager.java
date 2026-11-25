package net.dndats.hackersandslashers.client.effects.vfx;

import net.dndats.hackersandslashers.client.effects.vfx.impl.HitStopBlurVfx;
import net.dndats.hackersandslashers.client.effects.vfx.impl.SpeedLinesVfx;
import net.dndats.hackersandslashers.client.utils.DistortionFrameBufferHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Unified Client-Side Visual Effects Manager.
 *
 * Centralizes the registration, ticking, and multi-stage rendering dispatch of all modular VFX.
 * Coordinates screen-space post-processing shaders, 3D world geometry, and 2D viewport overlays.
 */
@OnlyIn(Dist.CLIENT)
public class VisualEffectsManager {

    private static final List<IVisualEffect> ACTIVE_VFX = new ArrayList<>();

    /**
     * Registers and begins execution of a new visual effect instance.
     */
    public static void spawn(IVisualEffect effect) {
        if (effect != null && !effect.isFinished()) {
            effect.onStart();
            ACTIVE_VFX.add(effect);
        }
    }

    /**
     * Updates all active visual effects and prunes finished instances.
     * Invoked once per client tick.
     */
    public static void tick() {
        if (ACTIVE_VFX.isEmpty()) return;

        for (IVisualEffect vfx : ACTIVE_VFX) {
            vfx.tick();
        }

        ACTIVE_VFX.removeIf(vfx -> {
            if (vfx.isFinished()) {
                vfx.onFinish();
                return true;
            }
            return false;
        });
    }

    /**
     * Dispatches screen-space post-processing effects at AFTER_LEVEL.
     * Captures the scene color buffer once per frame when any screen VFX is active.
     */
    public static void renderScreen(RenderLevelStageEvent event) {
        if (ACTIVE_VFX.isEmpty()) return;

        boolean hasScreenVfx = false;
        for (IVisualEffect vfx : ACTIVE_VFX) {
            if (vfx instanceof IScreenVfx screenVfx && !screenVfx.isFinished()) {
                hasScreenVfx = true;
                break;
            }
        }
        if (!hasScreenVfx) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        // Shared screen capture for all screen VFX running on this frame
        DistortionFrameBufferHelper.captureScreen(mc.getMainRenderTarget());
        int capturedTexId = DistortionFrameBufferHelper.getCapturedTextureId();
        if (capturedTexId <= 0) return;

        for (IVisualEffect vfx : ACTIVE_VFX) {
            if (vfx instanceof IScreenVfx screenVfx && !screenVfx.isFinished()) {
                screenVfx.renderScreen(event, capturedTexId);
            }
        }
    }

    /**
     * Dispatches 3D world geometry effects at AFTER_TRANSLUCENT_BLOCKS.
     */
    public static void renderWorld(RenderLevelStageEvent event) {
        if (ACTIVE_VFX.isEmpty()) return;

        for (IVisualEffect vfx : ACTIVE_VFX) {
            if (vfx instanceof IWorldVfx worldVfx && !worldVfx.isFinished()) {
                worldVfx.renderWorld(
                        event.getPoseStack(),
                        event.getCamera(),
                        event.getPartialTick().getGameTimeDeltaPartialTick(true)
                );
            }
        }
    }

    /**
     * Dispatches 2D viewport overlay effects during GUI rendering.
     */
    public static void renderGui(GuiGraphics guiGraphics, float partialTick) {
        if (ACTIVE_VFX.isEmpty()) return;

        for (IVisualEffect vfx : ACTIVE_VFX) {
            if (vfx instanceof IGuiVfx guiVfx && !guiVfx.isFinished()) {
                guiVfx.renderGui(guiGraphics, partialTick);
            }
        }
    }

    /**
     * Clears and cancels all active visual effects immediately.
     */
    public static void clear() {
        for (IVisualEffect vfx : ACTIVE_VFX) {
            vfx.cancel();
        }
        ACTIVE_VFX.clear();
    }

    /**
     * Clears all active visual effects matching the given identifier.
     */
    public static void clearById(String id) {
        ACTIVE_VFX.removeIf(vfx -> {
            if (vfx.getId().equalsIgnoreCase(id)) {
                vfx.cancel();
                return true;
            }
            return false;
        });
    }

    /**
     * @return True if any visual effect is actively running.
     */
    public static boolean hasActive() {
        return !ACTIVE_VFX.isEmpty();
    }

    // ─── Shorthand Convenience Methods ──────────────────────────────────────────

    /**
     * Triggers hitstop directional motion blur.
     */
    public static void triggerHitStopBlur(Player player, @Nullable Entity target, int ticks) {
        clearById(HitStopBlurVfx.ID);
        spawn(new HitStopBlurVfx(player, target, ticks));
    }

    /**
     * Triggers anime radial speed lines on the viewport.
     */
    public static void triggerSpeedLines(int ticks) {
        clearById(SpeedLinesVfx.ID);
        spawn(new SpeedLinesVfx(ticks));
    }
}

