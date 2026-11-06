package net.dndats.hackersandslashers.client.effects;

import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import net.dndats.api.animations.HnSPlayerActionController;
import net.dndats.api.animations.HnSPlayerAttackController;
import net.dndats.api.animations.HnSPlayerDefenseController;
import net.dndats.api.animations.PlayerAnimator;
import net.dndats.hackersandslashers.client.effects.distortion.DistortionManager;
import net.dndats.hackersandslashers.client.effects.distortion.DistortionType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

/**
 * Client-Side Hit Stop (Frame Freeze) Manager.
 *
 * Builds visceral action game feel by momentarily freezing animations of both the local player
 * and the struck target for a configurable duration in game ticks, creating the classic
 * impact freeze characteristic of AAA action combat titles.
 *
 * RULES:
 * - Only triggered when the attacker is the local player (Minecraft.getInstance().player).
 * - Local player is frozen via Player Animator (setDynamicSpeed(0) on active animation controllers).
 * - Target entity is frozen by locking its WalkAnimationState in RenderLivingEvent.Pre.
 * - The render event is NEVER canceled — only the model pose becomes static.
 */
@OnlyIn(Dist.CLIENT)
public class HitStopManager {

    // ─── State ───────────────────────────────────────────────────────────────────

    /** Target entity whose model pose should be frozen during hit stop. */
    @Nullable
    private static Entity frozenTarget = null;

    /** Remaining ticks of the active hit stop freeze. */
    private static int freezeTicks = 0;

    /**
     * Original animation speeds before freeze was applied.
     * Restored when hit stop expires to maintain smooth combat cadence.
     */
    private static float savedAttackSpeed = 1.0f;
    private static float savedActionSpeed = 1.0f;
    private static float savedDefenseSpeed = 1.0f;

    /**
     * Snapshot of the target's walk animation state at trigger time.
     * Used to freeze limb swings in RenderLivingEvent.Pre.
     */
    private static float savedTargetWalkPos = 0.0f;
    private static float savedTargetWalkSpeed = 0.0f;

    // ─── Public API ──────────────────────────────────────────────────────────────

    /**
     * Triggers hit stop for the local player.
     *
     * @param target The entity that was struck (mob or player). Can be null for dry hit stops.
     * @param ticks  Freeze duration in game ticks (typically 2-5 for light hits, 6-10 for heavy impact).
     */
    public static void trigger(@Nullable Entity target, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        boolean wasAlreadyActive = freezeTicks > 0;

        frozenTarget = target;
        freezeTicks = Math.max(1, ticks);

        // Snapshot target walk animation state to lock pose
        if (target instanceof LivingEntity living) {
            savedTargetWalkPos = living.walkAnimation.position();
            savedTargetWalkSpeed = living.walkAnimation.speed();
        }

        // Freeze player animation layers
        freezePlayerAnimation(mc.player, wasAlreadyActive);

        // Trigger directional motion blur if player was moving
        DistortionManager.triggerHitStopBlur(mc.player, target, freezeTicks);
    }

    /**
     * @return True if hit stop is currently active.
     */
    public static boolean isActive() {
        return freezeTicks > 0;
    }

    /**
     * @return The frozen target entity, or null if none.
     */
    @Nullable
    public static Entity getFrozenTarget() {
        return frozenTarget;
    }

    /**
     * @return Remaining ticks of the current hit stop.
     */
    public static int getRemainingTicks() {
        return freezeTicks;
    }

    /**
     * @return Target walk animation position captured at trigger time.
     */
    public static float getSavedTargetWalkPos() {
        return savedTargetWalkPos;
    }

    /**
     * @return Target walk animation speed captured at trigger time.
     */
    public static float getSavedTargetWalkSpeed() {
        return savedTargetWalkSpeed;
    }

    // ─── Tick Logic (Invoked by ClientHandler on ClientTickEvent.Pre) ────────────

    /**
     * Decrements the hit stop timer. Restores animation speeds and clears target reference on completion.
     */
    public static void tick() {
        if (freezeTicks <= 0) return;

        freezeTicks--;

        if (freezeTicks <= 0) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                unfreezePlayerAnimation(mc.player);
            }
            frozenTarget = null;
        }
    }

    /**
     * Immediately cancels and resets the hit stop state.
     */
    public static void forceCancel() {
        DistortionManager.clearType(DistortionType.HITSTOP_MOTION_BLUR);

        if (freezeTicks > 0) {
            freezeTicks = 0;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                unfreezePlayerAnimation(mc.player);
            }
            frozenTarget = null;
        }
    }

    // ─── Internals ────────────────────────────────────────────────────────────────

    /**
     * Freezes all Player Animator layers by setting dynamic speed to 0.
     */
    private static void freezePlayerAnimation(AbstractClientPlayer player, boolean wasAlreadyActive) {
        var attackLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ATTACK_LAYER);
        if (attackLayer instanceof HnSPlayerAttackController attackCtrl) {
            if (!wasAlreadyActive) savedAttackSpeed = attackCtrl.speedModifier.speed;
            attackCtrl.speedModifier.setDynamicSpeed(0.0f);
        }

        var actionLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ACTION_LAYER);
        if (actionLayer instanceof HnSPlayerActionController actionCtrl) {
            if (!wasAlreadyActive) savedActionSpeed = actionCtrl.speedModifier.speed;
            actionCtrl.speedModifier.setDynamicSpeed(0.0f);
        }

        var defenseLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.DEFENSE_LAYER);
        if (defenseLayer instanceof HnSPlayerDefenseController defenseCtrl) {
            if (!wasAlreadyActive) savedDefenseSpeed = defenseCtrl.speedModifier.speed;
            defenseCtrl.speedModifier.setDynamicSpeed(0.0f);
        }
    }

    /**
     * Restores previously saved animation speeds.
     */
    private static void unfreezePlayerAnimation(AbstractClientPlayer player) {
        var attackLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ATTACK_LAYER);
        if (attackLayer instanceof HnSPlayerAttackController attackCtrl) {
            attackCtrl.speedModifier.setDynamicSpeed(savedAttackSpeed);
        }

        var actionLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ACTION_LAYER);
        if (actionLayer instanceof HnSPlayerActionController actionCtrl) {
            actionCtrl.speedModifier.setDynamicSpeed(savedActionSpeed);
        }

        var defenseLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.DEFENSE_LAYER);
        if (defenseLayer instanceof HnSPlayerDefenseController defenseCtrl) {
            defenseCtrl.speedModifier.setDynamicSpeed(savedDefenseSpeed);
        }
    }
}
