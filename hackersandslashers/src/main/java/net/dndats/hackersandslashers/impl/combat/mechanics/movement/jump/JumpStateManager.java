package net.dndats.hackersandslashers.impl.combat.mechanics.movement.jump;

import net.dndats.hackersandslashers.common.data.JumpStateData;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncJumpState;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

public final class JumpStateManager {

    private JumpStateManager() {
    }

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

    public static JumpOrigin evaluateJumpInitiation(JumpOrigin current, boolean onGround, boolean environmentBlocked) {
        if (environmentBlocked || !onGround) {
            return current;
        }
        return JumpOrigin.GROUND_JUMP;
    }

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

    public static JumpOrigin evaluateInterruption(JumpOrigin current, boolean onGround) {
        if (onGround && current == JumpOrigin.NONE) {
            return current;
        }
        return JumpOrigin.INTERRUPTED;
    }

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

    public static JumpOrigin evaluateConsumption(JumpOrigin current) {
        return current == JumpOrigin.GROUND_JUMP ? JumpOrigin.GROUND_JUMP_CONSUMED : current;
    }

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

    public static boolean hasJumpedFromGround(@Nullable Player player) {
        if (player == null) {
            return false;
        }
        boolean environmentBlocked = PlayerHelper.isFlying(player) || player.isInWater() || player.onClimbable() || player.isPassenger();
        return evaluateHasJumpedFromGround(getOrigin(player), player.onGround(), environmentBlocked);
    }

    public static boolean evaluateHasJumpedFromGround(JumpOrigin origin, boolean onGround, boolean environmentBlocked) {
        if (onGround || environmentBlocked || origin == null) {
            return false;
        }
        return origin.allowsJumpActions();
    }

    public static boolean canNegateFallDamage(@Nullable Player player) {
        if (player == null) {
            return false;
        }
        boolean environmentBlocked = PlayerHelper.isFlying(player) || player.isInWater() || player.onClimbable() || player.isPassenger();
        return evaluateCanNegateFallDamage(getOrigin(player), environmentBlocked);
    }

    public static boolean evaluateCanNegateFallDamage(JumpOrigin origin, boolean environmentBlocked) {
        if (environmentBlocked || origin == null) {
            return false;
        }
        return origin.allowsFallNegation();
    }

    public static void applySyncedOrigin(@Nullable Player player, @Nullable JumpOrigin origin) {
        if (player == null || origin == null) {
            return;
        }
        getData(player).setOrigin(origin);
    }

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
