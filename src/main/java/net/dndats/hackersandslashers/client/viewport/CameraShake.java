package net.dndats.hackersandslashers.client.viewport;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.Random;

@OnlyIn(Dist.CLIENT)
public class CameraShake {

    private static int totalDuration = 0;
    private static int activeTicks = 0;
    private static float maxIntensity = 0.0f;
    private static final Random random = new Random();

    public static void triggerCameraShake(int durationTicks, float intensity) {
        if (activeTicks > 0 && intensity < maxIntensity) {
            return;
        }

        activeTicks = durationTicks;
        totalDuration = durationTicks;
        maxIntensity = Math.min(intensity, 5.0f);
    }

    public static void tick() {
        if (activeTicks > 0) {
            activeTicks--;
        }
    }

    public static void computeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (activeTicks > 0) {
            float progress = (float) activeTicks / (float) totalDuration;

            float currentPower = maxIntensity * (progress * progress);

            float pitchNoise = (random.nextFloat() - 0.5f) * 2 * currentPower;
            float yawNoise   = (random.nextFloat() - 0.5f) * 2 * currentPower;

            float rollNoise  = (random.nextFloat() - 0.5f) * 2 * (currentPower * 0.3f);

            event.setPitch(event.getPitch() + pitchNoise);
            event.setYaw(event.getYaw() + yawNoise);
            event.setRoll(event.getRoll() + rollNoise);
        }
    }
}