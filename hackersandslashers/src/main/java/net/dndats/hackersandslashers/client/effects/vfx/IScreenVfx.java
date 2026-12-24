package net.dndats.hackersandslashers.client.effects.vfx;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@OnlyIn(Dist.CLIENT)
public interface IScreenVfx extends IVisualEffect {

    void renderScreen(RenderLevelStageEvent event, int capturedTextureId);
}

