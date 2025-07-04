package net.dndats.hackersandslashers.client.viewport;

import net.dndats.hackersandslashers.client.effects.MarkedTargetsManager;
import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@OnlyIn(Dist.CLIENT)
public class StealthClientManager {

    private static final ConcurrentHashMap<UUID, Float> playerAlphas = new ConcurrentHashMap<>();

    private static double currentAnimatedValue = 0.0;
    private static double targetPveValue = 0.0;
    private static double targetPvpValue = 0.0;

    public static void setAlpha(float alpha, UUID uuid) {
        playerAlphas.put(uuid, alpha);
    }

    public static float getAlpha(UUID uuid) {
        return playerAlphas.getOrDefault(uuid, 1.0f);
    }

    public static void update(UUID uuid, float newValue) {
        playerAlphas.put(uuid, newValue);
    }

    public static void clearId(UUID uuid) {
        playerAlphas.remove(uuid);
    }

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
