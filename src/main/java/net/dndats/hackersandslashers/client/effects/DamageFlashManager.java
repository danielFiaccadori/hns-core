package net.dndats.hackersandslashers.client.effects;

import net.minecraft.world.entity.Entity;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.dndats.hackersandslashers.datapacks.enums.HitType;

public class DamageFlashManager {

    private static final ConcurrentHashMap<UUID, FlashInfo> ACTIVE_FLASHES = new ConcurrentHashMap<UUID, FlashInfo>();
    private static final ConcurrentHashMap<UUID, FlashInfo> PERMANENT_SQUASHES = new ConcurrentHashMap<UUID, FlashInfo>();

    public static void setFlash(Entity entity, int color, long durationMs, HitType hitType, float squashRatio, boolean isLethal, float moveDirX, float moveDirY, float moveDirZ) {
        FlashInfo info = new FlashInfo(color, System.currentTimeMillis(), durationMs, hitType, squashRatio, isLethal, moveDirX, moveDirY, moveDirZ);
        ACTIVE_FLASHES.put(entity.getUUID(), info);
    }

    public static void setFlash(Entity entity, int color, HitType hitType, float squashRatio, boolean isLethal, float moveDirX, float moveDirY, float moveDirZ) {
        setFlash(entity, color, 50L, hitType, squashRatio, isLethal, moveDirX, moveDirY, moveDirZ);
    }

    public static FlashInfo getFlashInfo(Entity entity) {
        FlashInfo info = ACTIVE_FLASHES.get(entity.getUUID());
        if (info == null) {
            info = PERMANENT_SQUASHES.get(entity.getUUID());
        }
        return info;
    }

    public static void clearFlash(Entity entity) {
        FlashInfo info = ACTIVE_FLASHES.remove(entity.getUUID());
        if (info != null && info.isLethal()) {
            boolean isVertical = Math.abs(info.moveDirY()) > Math.max(Math.abs(info.moveDirX()), Math.abs(info.moveDirZ()));
            if (isVertical) {
                PERMANENT_SQUASHES.put(entity.getUUID(), info);
            }
        }
    }

}
