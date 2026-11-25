package net.dndats.hackersandslashers.client.effects;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class MarkedTargetsManager {

    private static final ConcurrentHashMap<UUID, MarkedTargetInfo> ACTIVE_MARKED_TARGETS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<UUID, Boolean> EXPANDED_MODIFIERS = new ConcurrentHashMap<>();

    public static void toggleState(LivingEntity entity) {
        boolean currentState = isExpanded(entity);
        EXPANDED_MODIFIERS.put(entity.getUUID(), !currentState);
    }

    public static boolean isExpanded(LivingEntity entity) {
        return EXPANDED_MODIFIERS.getOrDefault(entity.getUUID(), false);
    }

    public static List<UUID> getActiveMarkedTargets() {
        return List.copyOf(ACTIVE_MARKED_TARGETS.keySet());
    }

    public static void addMarkedTarget(LivingEntity entity, int durationTicks) {
        if (entity == null) return;
        Level level = entity.level();

        long expirationTick = level.getGameTime() + durationTicks;

        MarkedTargetInfo info = new MarkedTargetInfo(expirationTick, durationTicks);
        ACTIVE_MARKED_TARGETS.put(entity.getUUID(), info);
    }

    public static boolean isMarked(LivingEntity entity) {
        return ACTIVE_MARKED_TARGETS.containsKey(entity.getUUID());
    }

    public static float getRemainingAlpha(LivingEntity entity) {
        MarkedTargetInfo info = ACTIVE_MARKED_TARGETS.get(entity.getUUID());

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
        for (UUID targetUUID : new HashSet<>(ACTIVE_MARKED_TARGETS.keySet())) {
            MarkedTargetInfo info = ACTIVE_MARKED_TARGETS.get(targetUUID);
            if (Minecraft.getInstance().level != null) {
                if (info != null && Minecraft.getInstance().level.getGameTime() >= info.expirationTicks()) {
                    ACTIVE_MARKED_TARGETS.remove(targetUUID);
                    EXPANDED_MODIFIERS.remove(targetUUID);
                }
            }
        }
    }

}
