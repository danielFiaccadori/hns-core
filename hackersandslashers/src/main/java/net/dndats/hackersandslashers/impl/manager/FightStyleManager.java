package net.dndats.hackersandslashers.impl.manager;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncRedirectedStyle;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manager responsible for tracking active moveset and fight style redirections per player.
 * Enforces a strict Depth-1 safety lock to prevent recursive or cyclic style redirections.
 */
public class FightStyleManager {

    private static final Map<UUID, ResourceLocation> REDIRECTED_STYLES = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> REDIRECTION_DEPTH = new ConcurrentHashMap<>();

    /**
     * Attempts to redirect a player's active fight style to a target style by UUID.
     * Enforces Depth-1 safety lock: if a redirection is already active, subsequent attempts are rejected.
     *
     * @param uuid          The player UUID.
     * @param targetStyleId Target FightStyle ResourceLocation.
     * @return True if redirection was successfully applied, false if blocked by Depth-1 lock or invalid arguments.
     */
    public static boolean setRedirectedStyle(UUID uuid, ResourceLocation targetStyleId) {
        if (uuid == null || targetStyleId == null) {
            return false;
        }

        int currentDepth = REDIRECTION_DEPTH.getOrDefault(uuid, 0);
        if (currentDepth >= 1) {
            HackersAndSlashers.LOGGER.warn("FightStyle redirection rejected for UUID {}: Depth-1 lock active (cannot redirect while redirected)", uuid);
            return false;
        }

        REDIRECTION_DEPTH.put(uuid, 1);
        REDIRECTED_STYLES.put(uuid, targetStyleId);
        return true;
    }

    /**
     * Attempts to redirect a player's active fight style to a target style.
     * Enforces Depth-1 safety lock: if a redirection is already active, subsequent attempts are rejected.
     *
     * @param player        The acting player.
     * @param targetStyleId Target FightStyle ResourceLocation.
     * @return True if redirection was successfully applied, false if blocked by Depth-1 lock or invalid arguments.
     */
    public static boolean setRedirectedStyle(Player player, ResourceLocation targetStyleId) {
        if (player == null) {
            return false;
        }
        boolean applied = setRedirectedStyle(player.getUUID(), targetStyleId);
        if (applied && player instanceof ServerPlayer sp && sp.connection != null) {
            PacketDistributor.sendToPlayer(sp, new S2C_PacketSyncRedirectedStyle(targetStyleId.toString()));
        }
        return applied;
    }

    /**
     * Gets the active redirected FightStyle ID for a player by UUID, if any.
     *
     * @param uuid The player UUID to query.
     * @return The redirected style ID, or null if no redirection is active.
     */
    public static ResourceLocation getRedirectedStyle(UUID uuid) {
        if (uuid == null) return null;
        return REDIRECTED_STYLES.get(uuid);
    }

    /**
     * Gets the active redirected FightStyle ID for a player, if any.
     *
     * @param player The player to query.
     * @return The redirected style ID, or null if no redirection is active.
     */
    public static ResourceLocation getRedirectedStyle(Player player) {
        if (player == null) return null;
        return getRedirectedStyle(player.getUUID());
    }

    /**
     * Checks if a player has an active fight style redirection by UUID.
     *
     * @param uuid The player UUID to query.
     * @return True if a redirection is currently active.
     */
    public static boolean hasRedirectedStyle(UUID uuid) {
        if (uuid == null) return false;
        return REDIRECTED_STYLES.containsKey(uuid);
    }

    /**
     * Checks if a player has an active fight style redirection.
     *
     * @param player The player to query.
     * @return True if a redirection is currently active.
     */
    public static boolean hasRedirectedStyle(Player player) {
        if (player == null) return false;
        return hasRedirectedStyle(player.getUUID());
    }

    /**
     * Clears any active fight style redirection and resets recursion depth for the player.
     *
     * @param player The acting player.
     */
    public static void clearRedirectedStyle(Player player) {
        if (player == null) return;
        clearPlayer(player.getUUID());
        if (player instanceof ServerPlayer sp && sp.connection != null) {
            PacketDistributor.sendToPlayer(sp, new S2C_PacketSyncRedirectedStyle(""));
        }
    }

    /**
     * Applies a server-synced FightStyle redirection change locally on the client without emitting packets.
     *
     * @param player     Local player receiving the sync update.
     * @param rawStyleId Redirected style ID string, or blank to clear redirection.
     */
    public static void applyClientSync(@Nullable Player player, @Nullable String rawStyleId) {
        if (player == null) {
            return;
        }
        if (rawStyleId == null || rawStyleId.isBlank()) {
            clearPlayer(player.getUUID());
            return;
        }
        ResourceLocation parsed = ResourceLocation.tryParse(rawStyleId.trim());
        if (parsed == null) {
            clearPlayer(player.getUUID());
            return;
        }
        REDIRECTION_DEPTH.put(player.getUUID(), 1);
        REDIRECTED_STYLES.put(player.getUUID(), parsed);
    }

    /**
     * Clears all tracking data for a player on disconnect or style reset.
     *
     * @param uuid The player UUID.
     */
    public static void clearPlayer(UUID uuid) {
        if (uuid == null) return;
        REDIRECTED_STYLES.remove(uuid);
        REDIRECTION_DEPTH.remove(uuid);
    }
}
