package net.dndats.hackersandslashers.client.effects.vfx;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * Base contract for all client-side visual effects in Hackers & Slashers.
 * Governs the lifecycle: initialization, ticking, lifetime checks, and termination.
 */
@OnlyIn(Dist.CLIENT)
public interface IVisualEffect {

    /**
     * @return Unique identifier of this visual effect (e.g. "motion_blur", "speedlines").
     */
    String getId();

    /**
     * @return True if the effect lifecycle has concluded and it can be safely pruned.
     */
    boolean isFinished();

    /**
     * Updates effect procedural animation, lifetime timers, and decays.
     * Invoked once per client tick.
     */
    void tick();

    /**
     * Called once when the effect is registered into the active pipeline.
     */
    default void onStart() {}

    /**
     * Called when the effect naturally concludes its lifetime.
     */
    default void onFinish() {}

    /**
     * Forces immediate early cancellation and cleanup.
     */
    default void cancel() {}
}

