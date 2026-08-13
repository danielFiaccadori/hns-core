package net.dndats.hackersandslashers.client.effects;

import net.dndats.hackersandslashers.datapacks.enums.HitType;

public record FlashInfo(int color, long spawnTime, HitType hitType, float squashRatio, boolean isLethal, float moveDirX, float moveDirY, float moveDirZ) {
}
