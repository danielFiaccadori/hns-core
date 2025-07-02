package net.dndats.hackersandslashers.client.viewport;

import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@OnlyIn(Dist.CLIENT)
public class StealthOMeterManager {

    private static double currentAnimatedValue = 0.0;
    private static double targetPveValue = 0.0;
    private static double targetPvpValue = 0.0;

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

    public static void calculatePvpAlertLevel() {
        LocalPlayer localPlayer = Minecraft.getInstance().player;
        if (localPlayer == null) return;

        for (Player otherPlayer : localPlayer.level().players()) {
            if (otherPlayer == localPlayer) continue;

            if (StealthHelper.isOnFov(otherPlayer, localPlayer, 180)) {
                setTargetPvpVisibility(90);
                break;
            } else {
                setTargetPvpVisibility(0);
            }

        }
    }

}
