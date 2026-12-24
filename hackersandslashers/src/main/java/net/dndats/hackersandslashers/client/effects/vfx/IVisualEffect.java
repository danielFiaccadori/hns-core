package net.dndats.hackersandslashers.client.effects.vfx;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public interface IVisualEffect {

    String getId();

    boolean isFinished();

    void tick();

    default void onStart() {}

    default void onFinish() {}

    default void cancel() {}
}

