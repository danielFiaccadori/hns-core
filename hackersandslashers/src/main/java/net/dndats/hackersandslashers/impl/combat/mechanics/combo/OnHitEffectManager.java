package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.minecraft.world.entity.LivingEntity;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.phys.Vec3;

public class OnHitEffectManager {

    private static final Map<UUID, Integer> SUSPENDED_ENTITIES = new ConcurrentHashMap<>();

    public static void applySuspendedGravity(LivingEntity entity, int ticks) {
        if (entity == null || ticks <= 0) return;
        
        UUID id = entity.getUUID();
        SUSPENDED_ENTITIES.put(id, ticks);
        
        Vec3 delta = entity.getDeltaMovement();
        entity.setDeltaMovement(delta.x, 0, delta.z);
        entity.hasImpulse = true;
    }

    public static void handleEntityTick(LivingEntity living) {
        UUID id = living.getUUID();
        Integer remainingTicks = SUSPENDED_ENTITIES.get(id);
        
        if (remainingTicks != null) {
            remainingTicks--;
            
            if (remainingTicks <= 0) {
                SUSPENDED_ENTITIES.remove(id);
            } else {
                SUSPENDED_ENTITIES.put(id, remainingTicks);
                
                Vec3 delta = living.getDeltaMovement();
                living.setDeltaMovement(delta.x, 0, delta.z);
                living.hasImpulse = true;
            }
        }
        handleCollisionModifierTick(living);
    }

    // Collision Modifiers
    public enum CollisionModifierType {
        DEFAULT, SOLID, GHOST
    }

    private static class CollisionModifierState {
        public CollisionModifierType type;
        public int ticks;
        public CollisionModifierState(CollisionModifierType type, int ticks) {
            this.type = type;
            this.ticks = ticks;
        }
    }

    private static final Map<UUID, CollisionModifierState> COLLISION_MODIFIERS = new ConcurrentHashMap<>();

    public static void applyCollisionModifier(LivingEntity entity, CollisionModifierType type, int ticks) {
        if (entity == null) return;
        if (type == CollisionModifierType.DEFAULT) {
            clearCollisionModifier(entity);
            return;
        }
        COLLISION_MODIFIERS.put(entity.getUUID(), new CollisionModifierState(type, ticks));
    }

    public static CollisionModifierType getCollisionModifier(LivingEntity entity) {
        if (entity == null) return CollisionModifierType.DEFAULT;
        CollisionModifierState state = COLLISION_MODIFIERS.get(entity.getUUID());
        return state != null ? state.type : CollisionModifierType.DEFAULT;
    }

    public static void clearCollisionModifier(LivingEntity entity) {
        if (entity != null) {
            COLLISION_MODIFIERS.remove(entity.getUUID());
        }
    }

    private static void handleCollisionModifierTick(LivingEntity living) {
        UUID id = living.getUUID();
        CollisionModifierState state = COLLISION_MODIFIERS.get(id);
        if (state != null) {
            if (state.ticks > 0) {
                state.ticks--;
                if (state.ticks <= 0) {
                    COLLISION_MODIFIERS.remove(id);
                }
            }
            // If ticks is -1 (or any negative), it means it's indefinite until manually cleared (e.g. attack ends).
        }
    }

}
