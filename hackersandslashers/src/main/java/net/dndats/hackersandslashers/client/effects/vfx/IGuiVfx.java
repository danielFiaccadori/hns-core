package net.dndats.hackersandslashers.client.effects.vfx;

import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public interface IGuiVfx extends IVisualEffect {

    void renderGui(GuiGraphics guiGraphics, float partialTick);
}

