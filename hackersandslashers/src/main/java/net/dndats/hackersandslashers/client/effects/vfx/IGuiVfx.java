package net.dndats.hackersandslashers.client.effects.vfx;

import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 2D GUI and viewport visual effect interface rendered as an overlay on the player's HUD.
 */
@OnlyIn(Dist.CLIENT)
public interface IGuiVfx extends IVisualEffect {

    /**
     * Renders 2D GUI overlay graphics.
     *
     * @param guiGraphics Gui graphics renderer.
     * @param partialTick Frame partial tick delta.
     */
    void renderGui(GuiGraphics guiGraphics, float partialTick);
}

