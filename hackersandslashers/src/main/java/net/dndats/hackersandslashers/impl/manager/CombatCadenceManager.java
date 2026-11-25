package net.dndats.hackersandslashers.impl.manager;

import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages event cadence and execution frequency (e.g. 3-hit passives) for players.
 * Pure logic — no direct NeoForge event subscriptions.
 */
public class CombatCadenceManager {

    private static final int CADENCE_RESET_TICKS = 100; // 5 seconds of inactivity resets counter
    private static final Map<UUID, Map<String, CadenceTracker>> TRACKERS = new ConcurrentHashMap<>();

    private static class CadenceTracker {
        int count = 0;
        int lastTick = 0;
    }

    /**
     * Tests whether a cadence condition passes for the player on this event trigger.
     * Advances the counter if matching.
     *
     * @param player     The player triggering the event (may be null).
     * @param eventKey   The unique event key (e.g. "on3AttackHit").
     * @param everyCount Required frequency count (e.g. 3).
     * @param chance     Required chance (0.0 to 1.0).
     * @return True if the event action should execute, false otherwise.
     */
    public static boolean testAndAdvance(Player player, String eventKey, int everyCount, float chance) {
        if (player == null || (everyCount <= 1 && chance >= 1.0f)) {
            return true;
        }

        // Test random chance first if applicable
        if (chance < 1.0f) {
            if (player.getRandom().nextFloat() > chance) {
                return false;
            }
        }

        if (everyCount <= 1) {
            return true;
        }

        Map<String, CadenceTracker> playerTrackers = TRACKERS.computeIfAbsent(player.getUUID(), k -> new ConcurrentHashMap<>());
        CadenceTracker tracker = playerTrackers.computeIfAbsent(eventKey, k -> new CadenceTracker());

        synchronized (tracker) {
            int currentTick = player.tickCount;
            if (currentTick - tracker.lastTick > CADENCE_RESET_TICKS) {
                tracker.count = 0;
            }
            tracker.lastTick = currentTick;
            tracker.count++;

            if (tracker.count >= everyCount) {
                tracker.count = 0;
                return true;
            }

            return false;
        }
    }

    /**
     * Clears all cadence counters for a specific player (e.g. on logout).
     *
     * @param playerUuid The UUID of the player.
     */
    public static void clearPlayer(UUID playerUuid) {
        if (playerUuid != null) {
            TRACKERS.remove(playerUuid);
        }
    }

    /**
     * Clears all cadence state globally (e.g. on server reload).
     */
    public static void clearAll() {
        TRACKERS.clear();
    }
}
