package net.dndats.hackersandslashers.client.viewport;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@OnlyIn(Dist.CLIENT)
public class StealthClientManager {

    private static final ConcurrentHashMap<UUID, Float> shadowFormIntensity = new ConcurrentHashMap<>();
    private static final Map<Integer, Integer> activeSenseEffect = new ConcurrentHashMap<>();

    private static double currentAnimatedValue = 0.0;
    private static double targetPveValue = 0.0;
    private static double targetPvpValue = 0.0;

    // Manages active sense effect

    public static void addEffect(int entityId, int durationTicks) {
        activeSenseEffect.put(entityId, durationTicks);
    }

    public static void updateActiveSense() {
        if (activeSenseEffect.isEmpty()) {
            return;
        }
        activeSenseEffect.replaceAll((entityId, ticksLeft) -> ticksLeft - 1);
        activeSenseEffect.entrySet().removeIf(entry -> entry.getValue() <= 0);
    }

    public static Map<Integer, Integer> getActiveEffects() {
        return activeSenseEffect;
    }

    // Manages shadow form

    public static float getShadowFormIntensity(UUID uuid) {
        return shadowFormIntensity.getOrDefault(uuid, 1.0f);
    }

    public static void updateShadowFormIntensity(UUID uuid, float newValue) {
        shadowFormIntensity.put(uuid, newValue);
    }

    public static void clearId(UUID uuid) {
        shadowFormIntensity.remove(uuid);
    }

    // Manages stealth'o meter (with easing)

    public static void setTargetPveVisibility(double newTarget) {
        targetPveValue = newTarget;
    }

    public static void setTargetPvpVisibility(double newTarget) {
        targetPvpValue = newTarget;
    }

    public static void updateAnimation() {
        final double SMOOTHING_FACTOR = 0.1;
        double finalTarget = Math.max(targetPveValue, targetPvpValue);
        currentAnimatedValue += (finalTarget - currentAnimatedValue) * SMOOTHING_FACTOR;
    }

    public static double getCurrentAnimatedValue() {
        return currentAnimatedValue;
    }

}
