package net.dndats.hackersandslashers.client.effects;

import net.dndats.hackersandslashers.scripting.enums.HitType;

public record FlashInfo(int color, long spawnTime, long durationMs, HitType hitType, float squashRatio, boolean isLethal, float moveDirX, float moveDirY, float moveDirZ) {
    public FlashInfo(int color, long spawnTime, HitType hitType, float squashRatio, boolean isLethal, float moveDirX, float moveDirY, float moveDirZ) {
        this(color, spawnTime, 50L, hitType, squashRatio, isLethal, moveDirX, moveDirY, moveDirZ);
    }
}
