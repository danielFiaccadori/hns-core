package net.dndats.hackersandslashers.client.effects.distortion;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Common contract for all modular distortion effects rendered in screen-space.
 */
@OnlyIn(Dist.CLIENT)
public interface IDistortionEffect {

    /**
     * @return The specific distortion classification.
     */
    DistortionType getType();

    /**
     * @return True if the effect has completed its lifecycle and should be pruned.
     */
    boolean isFinished();

    /**
     * Ticks effect animation, duration timers, or procedural decay.
     */
    void tick();

    /**
     * Dispatches the rendering of this distortion effect at AFTER_LEVEL.
     *
     * @param event The level render stage event.
     * @param capturedTextureId OpenGL texture ID containing the pre-captured scene color buffer.
     */
    void render(RenderLevelStageEvent event, int capturedTextureId);
}
