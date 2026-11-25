package net.dndats.hackersandslashers.client.effects.vfx;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Screen-space visual effect interface for post-processing and full-viewport shaders.
 * Dispatched at AFTER_LEVEL with the scene color buffer captured into a dedicated texture.
 */
@OnlyIn(Dist.CLIENT)
public interface IScreenVfx extends IVisualEffect {

    /**
     * Renders screen-space visual effect using the captured scene texture.
     *
     * @param event The level render stage event.
     * @param capturedTextureId OpenGL texture ID of the captured scene framebuffer.
     */
    void renderScreen(RenderLevelStageEvent event, int capturedTextureId);
}

