package net.dndats.hackersandslashers.client.animations;

import net.minecraft.world.entity.LivingEntity;

public class ActiveRenderEntity {
    private static final ThreadLocal<LivingEntity> CURRENT_ENTITY = new ThreadLocal<>();

    public static void set(LivingEntity entity) {
        CURRENT_ENTITY.set(entity);
    }

    public static void clear() {
        CURRENT_ENTITY.remove();
    }

    public static LivingEntity get() {
        return CURRENT_ENTITY.get();
    }
}
