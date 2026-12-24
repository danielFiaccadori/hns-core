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

public class FightStyleManager {

    private static final Map<UUID, ResourceLocation> REDIRECTED_STYLES = new ConcurrentHashMap<>();
    // Depth-1 lock prevents cyclic style redirections
    private static final Map<UUID, Integer> REDIRECTION_DEPTH = new ConcurrentHashMap<>();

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

    public static ResourceLocation getRedirectedStyle(UUID uuid) {
        if (uuid == null) return null;
        return REDIRECTED_STYLES.get(uuid);
    }

    public static ResourceLocation getRedirectedStyle(Player player) {
        if (player == null) return null;
        return getRedirectedStyle(player.getUUID());
    }

    public static boolean hasRedirectedStyle(UUID uuid) {
        if (uuid == null) return false;
        return REDIRECTED_STYLES.containsKey(uuid);
    }

    public static boolean hasRedirectedStyle(Player player) {
        if (player == null) return false;
        return hasRedirectedStyle(player.getUUID());
    }

    public static void clearRedirectedStyle(Player player) {
        if (player == null) return;
        clearPlayer(player.getUUID());
        if (player instanceof ServerPlayer sp && sp.connection != null) {
            PacketDistributor.sendToPlayer(sp, new S2C_PacketSyncRedirectedStyle(""));
        }
    }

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

    public static void clearPlayer(UUID uuid) {
        if (uuid == null) return;
        REDIRECTED_STYLES.remove(uuid);
        REDIRECTION_DEPTH.remove(uuid);
    }
}
