package net.dndats.hackersandslashers.client.effects;

import net.minecraft.world.entity.Entity;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class DamageFlashManager {

    private static final ConcurrentHashMap<UUID, FlashInfo> ACTIVE_FLASHES = new ConcurrentHashMap<UUID, FlashInfo>();

    public static void setFlash(Entity entity, int color) {
        ACTIVE_FLASHES.put(entity.getUUID(), new FlashInfo(color, System.currentTimeMillis()));
    }

    public static FlashInfo getFlashInfo(Entity entity) {
        return ACTIVE_FLASHES.get(entity.getUUID());
    }

    public static void clearFlash(Entity entity) {
        ACTIVE_FLASHES.remove(entity.getUUID());
    }

}
