package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.google.gson.JsonObject;
import net.dndats.hnscript.scripting.execution.HnsClientSchedulerBridge;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Bridge decoupling common {@link ActionExecutor} logic from {@code @OnlyIn(Dist.CLIENT)} classes.
 * Registered only on the client during client setup, preventing dedicated server classloading failures.
 */
public interface ClientScriptActionBridge {

    /**
     * Checks whether movement-gated impulses should cancel for the local client player when no movement keys are pressed.
     *
     * @param player The executing player.
     * @return {@code true} if execution should be aborted on client.
     */
    boolean shouldCancelMovementImpulse(Player player);

    /**
     * Applies client-side impulse dash VFX and combo pass-through state updates.
     *
     * @param player                The executing player.
     * @param targetVelocity        Resulting velocity vector.
     * @param canPassThroughTargets Whether impulse allows passing through entities.
     */
    void applyClientImpulseEffects(Player player, Vec3 targetVelocity, boolean canPassThroughTargets);

    /**
     * Triggers dash VFX, camera tilt, and collision pass-through flags without overwriting velocity.
     */
    default void triggerDashVisuals(Player player, Vec3 impulseVector, boolean canPassThroughTargets) {
    }

    /**
     * Reads the local client player's normalized {@code [moveForward, moveStrafe]} movement input.
     */
    default float[] getClientMovementInput() {
        return new float[]{0.0f, 0.0f};
    }

    /**
     * Triggers weapon texture envelopment overlays on client entities.
     *
     * @param player The player applying the envelopment.
     * @param params Envelopment action parameters.
     */
    void triggerEnvelopment(Player player, JsonObject params);

    /**
     * Replaces the active client crosshair override profile.
     *
     * @param texture Texture path or asset identifier.
     * @param track   Optional audio track identifier.
     */
    void replaceCrosshair(String texture, @Nullable String track);

    /**
     * Executes a custom inline combo step on the client combat state machine.
     *
     * @param player  The executing player.
     * @param stepObj JSON object describing the combo step.
     * @return {@code true} if the attack step started execution, {@code false} if skipped or invalid.
     */
    boolean triggerCustomAttackStep(Player player, JsonObject stepObj);

    /**
     * Triggers follow-up auto attacks on the client combo state machine.
     *
     * @param player        The executing player.
     * @param count         Number of queued auto attacks.
     * @param isPowerAttack Whether the step counts as a power attack.
     * @param comboIndex    Optional combo index override (-1 to leave unchanged).
     */
    void triggerComboAutoAttack(Player player, int count, boolean isPowerAttack, int comboIndex);

    /**
     * Spawns a client-local {@code DummyVfxEntity} visible only to the local player (for {@code for self}).
     *
     * @param anchor Anchor entity whose coordinates and orientation seed the VFX.
     * @param params VFX action parameters.
     */
    void spawnClientVfxEntity(Entity anchor, JsonObject params);

    /**
     * Attaches a client-side Blockbench {@code .geo.json} VFX mesh onto an anchor entity.
     *
     * @param anchor Anchor entity receiving the attached VFX layer.
     * @param params Action parameters specifying model, texture, animation, duration, and styling.
     */
    void attachPlayerVfx(Entity anchor, JsonObject params);

    /**
     * Triggers a purely visual client-side terrain block distortion around an impact position.
     *
     * @param anchor Optional anchor entity used as fallback origin when {@code position} is omitted.
     * @param params Action parameters defining radius, height, inward/outward tilt, and fade timings.
     */
    default void triggerTerrainDistortion(@Nullable Entity anchor, JsonObject params) {
    }

    /**
     * Triggers parameterized player afterimage sampling on the client.
     *
     * @param player Player whose silhouette/model is sampled into afterimages.
     * @param params Action parameters defining duration, color, type, intervalMs, lifetimeMs, minDistance, and alpha.
     */
    default void triggerAfterimage(Player player, JsonObject params) {
    }

    /**
     * Triggers a client-side viewport camera shake for the local player.
     *
     * @param duration  Shake duration in ticks.
     * @param intensity Peak camera shake intensity.
     */
    void playCameraShake(int duration, float intensity);

    /**
     * Triggers a client-side hitstop impact freeze for the local player and optional struck target.
     *
     * @param target Optional struck entity to freeze alongside the local player.
     * @param ticks  Freeze duration in ticks.
     */
    void triggerHitStop(@Nullable Entity target, int ticks);

    /**
     * Schedules a delayed script callback to execute on the client tick thread after {@code ticks} ticks.
     *
     * @param action Callback to execute once the delay expires.
     * @param ticks  Delay duration in client ticks.
     */
    void scheduleClientTicks(Runnable action, int ticks);

    /**
     * Configures the local movement slowdown ratio applied while holding attack input.
     */
    default void setHoldSlowdown(Player player, float reduction) {
    }

    /**
     * Checks whether the local client camera is currently in first-person perspective.
     */
    default boolean isFirstPerson() {
        return false;
    }

    /**
     * Plays a client-initiated player animation on the requested layer (and syncs to server).
     */
    default void playClientAnimation(
            Player player,
            String clientAnimationId,
            @Nullable String serverAnimationId,
            float speed,
            boolean mirror,
            @Nullable String layer
    ) {
        playClientAnimation(player, clientAnimationId, null, serverAnimationId, speed, mirror, layer);
    }

    /**
     * Plays a client-initiated player animation with optional first-person variant on the requested layer (and syncs to server).
     */
    default void playClientAnimation(
            Player player,
            String thirdPersonAnimationId,
            @Nullable String firstPersonAnimationId,
            @Nullable String serverAnimationId,
            float speed,
            boolean mirror,
            @Nullable String layer
    ) {
    }

    /**
     * Registry holder storing the active client-side bridge instance when running on {@code Dist.CLIENT}.
     */
    final class Holder {
        private static volatile ClientScriptActionBridge instance;

        private Holder() {
        }

        public static void register(ClientScriptActionBridge bridge) {
            instance = bridge;
            HnsClientSchedulerBridge.register(bridge != null ? bridge::scheduleClientTicks : null);
        }

        @Nullable
        public static ClientScriptActionBridge get() {
            return instance;
        }
    }
}

