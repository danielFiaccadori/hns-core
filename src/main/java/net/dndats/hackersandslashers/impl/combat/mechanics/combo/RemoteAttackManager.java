package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class RemoteAttackManager {

    public static class RemoteTrail {
        public int warmupLeft; // <-- Novo!
        public int ticksLeft;
        public boolean isOffhand;
        public BladeTracker.AttackShape shape;
        public BladeTracker.SwingDirection direction;

        public RemoteTrail(int warmupLeft, int ticksLeft, boolean isOffhand, BladeTracker.AttackShape shape, BladeTracker.SwingDirection direction) {
            this.warmupLeft = warmupLeft;
            this.ticksLeft = ticksLeft;
            this.isOffhand = isOffhand;
            this.shape = shape;
            this.direction = direction;
        }
    }

    private static final Map<Integer, RemoteTrail> activeAttacks = new ConcurrentHashMap<>();

    public static void startAttack(int entityId, int delay, int duration, boolean isOffhand, BladeTracker.AttackShape shape, BladeTracker.SwingDirection direction) {
        activeAttacks.put(entityId, new RemoteTrail(delay, duration + 2, isOffhand, shape, direction));
    }

    public static void tick() {
        var iterator = activeAttacks.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            var trail = entry.getValue();

            if (trail.warmupLeft > 0) {
                trail.warmupLeft--;
            } else {
                trail.ticksLeft--;
                if (trail.ticksLeft <= 0) {
                    iterator.remove();
                }
            }
        }
    }

    public static RemoteTrail getTrail(int entityId) {
        return activeAttacks.get(entityId);
    }
}