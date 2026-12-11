package net.dndats.hackersandslashers.impl.combat.mechanics.movement.jump;

import net.dndats.hackersandslashers.common.data.JumpStateData;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncJumpState;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Central manager acting as the single source of truth for whether a player is airborne
 * from a voluntary ground jump versus an external push, knockback, or un-jumped drop.
 */
public final class JumpStateManager {

    private JumpStateManager() {
    }

    /**
     * Marks a player as having initiated a ground jump when eligible (not flying, swimming, climbing, or riding).
     * Ignores re-entry when already interrupted mid-air.
     *
     * @param player The jumping player.
     */
    public static void onPlayerJump(@Nullable Player player) {
        if (player == null) {
            return;
        }
        boolean blocked = PlayerHelper.isFlying(player) || player.isInWater() || player.onClimbable() || player.isPassenger();
        JumpOrigin current = getOrigin(player);
        JumpOrigin next = evaluateJumpInitiation(current, player.onGround(), blocked);
        if (next != current) {
            setOrigin(player, next, false);
        }
    }

    /**
     * Evaluates the resulting {@link JumpOrigin} when a player attempts to initiate a ground jump.
     */
    public static JumpOrigin evaluateJumpInitiation(JumpOrigin current, boolean onGround, boolean environmentBlocked) {
        if (environmentBlocked || !onGround) {
            return current;
        }
        return JumpOrigin.GROUND_JUMP;
    }

    /**
     * Immediately interrupts any active jump (e.g., due to knockback, external launch, or hit stagger)
     * and synchronizes the interrupted state from server to client.
     *
     * @param player The affected player.
     */
    public static void interruptJump(@Nullable Player player) {
        if (player == null) {
            return;
        }
        JumpOrigin current = getOrigin(player);
        JumpOrigin next = evaluateInterruption(current, player.onGround());
        if (next != current) {
            setOrigin(player, next, true);
        }
    }

    /**
     * Evaluates the resulting {@link JumpOrigin} upon an external interruption such as knockback or hit stagger.
     */
    public static JumpOrigin evaluateInterruption(JumpOrigin current, boolean onGround) {
        if (onGround && current == JumpOrigin.NONE) {
            return current;
        }
        return JumpOrigin.INTERRUPTED;
    }

    /**
     * Consumes the jump-action eligibility flag after a single-use airborne strike (e.g., {@code jump_attack}),
     * without retroactively exposing a voluntary jump to un-jumped fall restrictions.
     *
     * @param player The attacking player.
     */
    public static void consumeJumpEligibility(@Nullable Player player) {
        if (player == null) {
            return;
        }
        JumpOrigin current = getOrigin(player);
        JumpOrigin next = evaluateConsumption(current);
        if (next != current) {
            setOrigin(player, next, true);
        }
    }

    /**
     * Evaluates the resulting {@link JumpOrigin} after consuming single-use jump attack eligibility.
     */
    public static JumpOrigin evaluateConsumption(JumpOrigin current) {
        return current == JumpOrigin.GROUND_JUMP ? JumpOrigin.GROUND_JUMP_CONSUMED : current;
    }

    /**
     * Advances jump lifecycle checks on post-tick so landing fall damage evaluates before grounded reset occurs.
     *
     * @param player The ticked player.
     */
    public static void tickJumpState(@Nullable Player player) {
        if (player == null) {
            return;
        }
        JumpOrigin current = getOrigin(player);
        boolean environmentBlocked = PlayerHelper.isFlying(player) || player.isInWater() || player.onClimbable() || player.isPassenger();
        JumpOrigin next = evaluateTickTransition(current, player.onGround(), player.getDeltaMovement().y, environmentBlocked);
        if (next != current) {
            setOrigin(player, next, false);
        }
    }

    /**
     * Evaluates the post-tick lifecycle transition for {@link JumpOrigin}.
     */
    public static JumpOrigin evaluateTickTransition(JumpOrigin current, boolean onGround, double velocityY, boolean environmentBlocked) {
        if (current == JumpOrigin.NONE) {
            return JumpOrigin.NONE;
        }
        if (environmentBlocked) {
            return JumpOrigin.INTERRUPTED;
        }
        if (onGround && velocityY <= 0.0) {
            return JumpOrigin.NONE;
        }
        return current;
    }

    /**
     * Returns {@code true} when the player is currently airborne strictly due to a voluntary, uninterrupted ground jump.
     *
     * @param player The player to inspect.
     * @return {@code true} if airborne from an uninterrupted ground jump.
     */
    public static boolean hasJumpedFromGround(@Nullable Player player) {
        if (player == null) {
            return false;
        }
        boolean environmentBlocked = PlayerHelper.isFlying(player) || player.isInWater() || player.onClimbable() || player.isPassenger();
        return evaluateHasJumpedFromGround(getOrigin(player), player.onGround(), environmentBlocked);
    }

    /**
     * Evaluates whether jump-gated combat/animation actions are currently permitted.
     */
    public static boolean evaluateHasJumpedFromGround(JumpOrigin origin, boolean onGround, boolean environmentBlocked) {
        if (onGround || environmentBlocked || origin == null) {
            return false;
        }
        return origin.allowsJumpActions();
    }

    /**
     * Returns {@code true} when the player's current airborne/landing state permits rolling to negate fall damage.
     *
     * @param player The landing player.
     * @return {@code true} if the fall originated from an uninterrupted ground jump.
     */
    public static boolean canNegateFallDamage(@Nullable Player player) {
        if (player == null) {
            return false;
        }
        boolean environmentBlocked = PlayerHelper.isFlying(player) || player.isInWater() || player.onClimbable() || player.isPassenger();
        return evaluateCanNegateFallDamage(getOrigin(player), environmentBlocked);
    }

    /**
     * Evaluates whether incoming {@code DamageTypes.FALL} can be negated by rolling.
     */
    public static boolean evaluateCanNegateFallDamage(JumpOrigin origin, boolean environmentBlocked) {
        if (environmentBlocked || origin == null) {
            return false;
        }
        return origin.allowsFallNegation();
    }

    /**
     * Applies a synchronized {@link JumpOrigin} update directly on the client.
     *
     * @param player The local player.
     * @param origin Synchronized origin from the server.
     */
    public static void applySyncedOrigin(@Nullable Player player, @Nullable JumpOrigin origin) {
        if (player == null || origin == null) {
            return;
        }
        getData(player).setOrigin(origin);
    }

    /**
     * Returns the raw {@link JumpOrigin} stored for {@code player}.
     *
     * @param player The player to inspect.
     * @return Current {@link JumpOrigin}, or {@link JumpOrigin#NONE}.
     */
    public static JumpOrigin getOrigin(@Nullable Player player) {
        if (player == null) {
            return JumpOrigin.NONE;
        }
        return getData(player).getOrigin();
    }

    private static void setOrigin(Player player, JumpOrigin newOrigin, boolean syncToClient) {
        JumpStateData data = getData(player);
        JumpOrigin previous = data.getOrigin();
        data.setOrigin(newOrigin);

        if (syncToClient && previous != newOrigin && !player.level().isClientSide()
                && player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
            PacketDistributor.sendToPlayer(serverPlayer, new S2C_PacketSyncJumpState(newOrigin.ordinal()));
        }
    }

    private static JumpStateData getData(Player player) {
        return player.getData(ModDataAttachments.JUMP_STATE);
    }
}
