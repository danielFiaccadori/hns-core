package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class RemoteAttackManager {

    private static final Map<Integer, Integer> activeAttacks = new ConcurrentHashMap<>();
    private static final Map<Integer, Boolean> attackHandedness = new ConcurrentHashMap<>();

    public static void startAttack(int entityId, int duration, boolean isOffhand) {
        activeAttacks.put(entityId, duration + 2);
        attackHandedness.put(entityId, isOffhand);
    }

    public static void tick() {
        activeAttacks.entrySet().removeIf(entry -> {
            int ticksLeft = entry.getValue() - 1;
            entry.setValue(ticksLeft);
            if (ticksLeft <= 0) {
                attackHandedness.remove(entry.getKey());
                return true;
            }
            return false;
        });
    }

    public static boolean isEntityAttacking(int entityId) {
        return activeAttacks.containsKey(entityId);
    }

    public static boolean isOffhandAttack(int entityId) {
        return attackHandedness.getOrDefault(entityId, false);
    }
}