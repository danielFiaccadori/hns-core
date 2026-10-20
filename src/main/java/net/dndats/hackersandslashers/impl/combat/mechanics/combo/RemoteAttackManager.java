package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class RemoteAttackManager {

    public static class RemoteTrail {
        public boolean isOffhand;
        public net.dndats.hackersandslashers.datapacks.enums.HitType shape;
        public BladeTracker.SwingDirection direction;

        public RemoteTrail(boolean isOffhand, net.dndats.hackersandslashers.datapacks.enums.HitType shape, BladeTracker.SwingDirection direction) {
            this.isOffhand = isOffhand;
            this.shape = shape;
            this.direction = direction;
        }
    }

    private static final Map<Integer, RemoteTrail> activeAttacks = new ConcurrentHashMap<>();

    public static void startAttack(int entityId, boolean isOffhand, net.dndats.hackersandslashers.datapacks.enums.HitType shape, BladeTracker.SwingDirection direction) {
        activeAttacks.put(entityId, new RemoteTrail(isOffhand, shape, direction));
    }

    public static void stopAttack(int entityId) {
        activeAttacks.remove(entityId);
        // Seal trails so the next attack from this remote player creates a fresh instance
        TrailSystem.sealCurrentTrails(entityId);
        TrailSystem.detachThrustTrails(entityId);
    }

    public static void tick() {
        // Ticks are no longer required for cleanup as stops are explicit.
    }

    public static RemoteTrail getTrail(int entityId) {
        return activeAttacks.get(entityId);
    }
}