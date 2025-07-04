package net.dndats.hackersandslashers.client.effects;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.HashSet;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

public class MarkedTargetsManager {

    private static final ConcurrentHashMap<Integer, MarkedTargetInfo> ACTIVE_MARKED_TARGETS = new ConcurrentHashMap<>();

    public static List<Integer> getActiveMarkedTargets() {
        return List.copyOf(ACTIVE_MARKED_TARGETS.keySet());
    }

    public static void addMarkedTarget(LivingEntity entity, int durationTicks) {
        if (entity == null) return;
        Level level = entity.level();

        long expirationTick = level.getGameTime() + durationTicks;

        MarkedTargetInfo info = new MarkedTargetInfo(expirationTick, durationTicks);
        ACTIVE_MARKED_TARGETS.put(entity.getId(), info);
    }

    public static boolean isMarked(LivingEntity entity) {
        return ACTIVE_MARKED_TARGETS.containsKey(entity.getId());
    }

    public static float getRemainingAlpha(LivingEntity entity) {
        MarkedTargetInfo info = ACTIVE_MARKED_TARGETS.get(entity.getId());

        if (info == null) {
            return 0.0f;
        }

        long timeLeft = info.expirationTicks() - entity.level().getGameTime();

        if (timeLeft <= 0) {
            return 0.0f;
        }

        float alphaPercentage = (float)timeLeft / (float)info.totalDurationTicks();
        float easedPercentage = 1 - (1 - alphaPercentage) * (1 - alphaPercentage);

        return Mth.clamp(easedPercentage, 0.0f, 1.0f);
    }

    public static void cleanupExpiredTargets() {
        for (Integer targetId : new HashSet<>(ACTIVE_MARKED_TARGETS.keySet())) {
            MarkedTargetInfo info = ACTIVE_MARKED_TARGETS.get(targetId);
            if (Minecraft.getInstance().level != null) {
                if (info != null && Minecraft.getInstance().level.getGameTime() >= info.expirationTicks()) {
                    ACTIVE_MARKED_TARGETS.remove(targetId);
                }
            }
        }
    }

}
