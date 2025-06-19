package net.dndats.hackersandslashers.client.viewport;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class ClientStealthOMeterEasing {
    private static double currentAnimatedVisibility = 0.0;
    private static double targetVisibility = 0.0;

    public static void setTargetVisibility(double newTarget) {
        targetVisibility = newTarget;
    }

    public static void updateAnimation() {
        final double SMOOTHING_FACTOR = 0.1;
        currentAnimatedVisibility += (targetVisibility - currentAnimatedVisibility) * SMOOTHING_FACTOR;
    }

    public static double getCurrentAnimatedVisibility() {
        return currentAnimatedVisibility;
    }
}
