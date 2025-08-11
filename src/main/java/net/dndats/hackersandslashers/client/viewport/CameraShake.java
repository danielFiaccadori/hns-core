package net.dndats.hackersandslashers.client.viewport;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.Random;

@OnlyIn(Dist.CLIENT)
public class CameraShake {

    private static int shakeDuration = 0; // Duration of the shake in ticks
    private static float shakeIntensity = 0.0f; // Initial intensity of the shake
    private static float currentIntensity = 0.0f; // Intensity that decreases over time
    private static final Random random = new Random(); // Random generator for offsets

    public static void triggerCameraShake(int duration, float intensity) {
        shakeDuration = duration;
        shakeIntensity = Math.min(intensity, 10);
        currentIntensity = intensity;
    }

    public static void computeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (shakeDuration > 0) {
            currentIntensity = shakeIntensity * ((float) shakeDuration / (shakeDuration + 1));

            float pitchOffset = (float) Math.sin(random.nextDouble() * Math.PI * 2) * currentIntensity;
            float yawOffset = (float) Math.sin(random.nextDouble() * Math.PI * 2) * currentIntensity;
            float rollOffset = (float) Math.sin(random.nextDouble() * Math.PI * 2) * currentIntensity;

            event.setPitch(event.getPitch() + pitchOffset);
            event.setYaw(event.getYaw() + yawOffset);
            event.setRoll(event.getRoll() + rollOffset);

            shakeDuration--;
        }
    }
}

