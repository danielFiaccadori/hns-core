package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class RemoteAttackManager {

    private static final Map<Integer, Integer> activeAttacks = new ConcurrentHashMap<>();

    public static void startAttack(int entityId, int duration) {
        activeAttacks.put(entityId, duration + 5);
    }

    public static void tick() {
        activeAttacks.entrySet().removeIf(entry -> {
            int ticksLeft = entry.getValue() - 1;
            entry.setValue(ticksLeft);
            return ticksLeft <= 0;
        });
    }

    public static boolean isEntityAttacking(int entityId) {
        return activeAttacks.containsKey(entityId);
    }

}