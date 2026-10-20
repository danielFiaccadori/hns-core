package net.dndats.hackersandslashers.utils.helper;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import net.dndats.api.animations.HnSPlayerParkourController;
import net.dndats.api.animations.PlayerAnimator;
import net.dndats.hackersandslashers.client.utils.ClientUtils;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Utility helper class for combat states, attack phase evaluation, and action locks.
 * Centralizes state queries across handlers and managers according to AAA combat principles.
 */
public class CombatHelper {

    /**
     * Evaluates if the player is currently in the startup phase (windup/anticipation) of an attack.
     * During this phase, attacks can be feinted or canceled into defensive maneuvers.
     *
     * @param player The target player.
     * @return True if an attack is active and has not yet triggered its damage window start.
     */
    public static boolean isInAttackStartup(Player player) {
        if (player == null || !player.level().isClientSide()) return false;
        ClientCombatState state = ComboManager.getState(player);
        if (state == null || state.currentMoveId == null) return false;
        return !state.firedInstructions.contains("attack_window_start");
    }

    /**
     * Evaluates if the player is currently in the active hitbox window of an attack.
     * During this phase, all canceling and conflicting actions are locked to ensure deterministic collision calculation.
     *
     * @param player The target player.
     * @return True if the attack window has opened and has not yet closed.
     */
    public static boolean isInActiveHitbox(Player player) {
        if (player == null || !player.level().isClientSide()) return false;
        ClientCombatState state = ComboManager.getState(player);
        if (state == null || state.currentMoveId == null) return false;
        return state.firedInstructions.contains("attack_window_start")
                && !state.firedInstructions.contains("attack_window_end");
    }

    /**
     * Evaluates if the player is currently in the recovery phase (follow-through) of an attack.
     * During this phase, damage has finished and early cancels (such as dodge cancels) are permitted.
     *
     * @param player The target player.
     * @return True if the attack window has closed while the move is still active.
     */
    public static boolean isInAttackRecovery(Player player) {
        if (player == null || !player.level().isClientSide()) return false;
        ClientCombatState state = ComboManager.getState(player);
        if (state == null || state.currentMoveId == null) return false;
        return state.firedInstructions.contains("attack_window_end");
    }

    /**
     * Evaluates if the player is currently charging a heavy or power attack.
     *
     * @param player The target player.
     * @return True if the player is holding down attack or charging a power attack.
     */
    public static boolean isChargingAttack(Player player) {
        if (player == null || !player.level().isClientSide()) return false;
        ClientCombatState state = ComboManager.getState(player);
        if (state == null) return false;
        return state.isPowerAttackCharging || state.pressStartTick != -1;
    }

    /**
     * Evaluates if the player is hard-locked from initiating actions or cancels.
     *
     * @param player The target player.
     * @return True if inside an active attack damage window.
     */
    public static boolean isActionLocked(Player player) {
        return isInActiveHitbox(player);
    }

    /**
     * Checks if the player is actively executing a parkour maneuver (roll, dash, vault, etc.).
     *
     * @param player The target player.
     * @return True if dodging, rolling, dashing, or if the parkour animation layer is actively playing.
     */
    public static boolean isPerformingParkour(Player player) {
        if (player == null) return false;
        if (PlayerHelper.isDodging(player)) return true;

        if (player.level().isClientSide()) {
            ClientCombatState state = ComboManager.getState(player);
            if (state != null && (state.isRolling || state.isDashing)) return true;

            if (player instanceof AbstractClientPlayer clientPlayer) {
                var parkourLayer = PlayerAnimationAccess.getPlayerAnimationLayer(clientPlayer, PlayerAnimator.PARKOUR_LAYER);
                if (parkourLayer instanceof HnSPlayerParkourController pkCtrl) {
                    if (pkCtrl.isActive() && pkCtrl.currentAnim != null) {
                        String path = pkCtrl.currentAnim.getPath();
                        return path.contains("roll") || path.contains("dodge") || path.contains("dash") || path.contains("vault") || path.contains("kick_off");
                    }
                }
            }
        }

        return false;
    }

    /**
     * Checks specifically if the player is actively rolling on the ground or in the air.
     *
     * @param player The target player.
     * @return True if the roll state is active or a roll animation is playing.
     */
    public static boolean isPerformingRoll(Player player) {
        if (player == null) return false;
        if (!player.level().isClientSide()) return PlayerHelper.isDodging(player);

        ClientCombatState state = ComboManager.getState(player);
        if (state != null && state.isRolling) return true;

        if (player instanceof AbstractClientPlayer clientPlayer) {
            var parkourLayer = PlayerAnimationAccess.getPlayerAnimationLayer(clientPlayer, PlayerAnimator.PARKOUR_LAYER);
            if (parkourLayer instanceof HnSPlayerParkourController pkCtrl) {
                if (pkCtrl.isActive() && pkCtrl.currentAnim != null) {
                    String path = pkCtrl.currentAnim.getPath();
                    return path.contains("roll") || path.contains("dodge");
                }
            }
        }

        return false;
    }
}
