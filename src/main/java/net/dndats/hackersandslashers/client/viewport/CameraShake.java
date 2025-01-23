package net.dndats.hackersandslashers.client.viewport;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.Random;

@OnlyIn(Dist.CLIENT)
public class CameraShake {

    private static int shakeDuration = 0; // Duration of the shake in ticks
    private static float shakeIntensity = 0.0f; // Intensity of the shake
    private static final Random random = new Random(); // Random generator for offsets

    public static void triggerCameraShake(int duration, float intensity) {
        shakeDuration = duration;
        shakeIntensity = intensity;
    }

    public static void computeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (shakeDuration > 0) {
            // Generate random offsets for pitch, yaw, and roll
            float pitchOffset = (random.nextFloat() - 0.5f) * 2.0f * shakeIntensity; // Random between -intensity and +intensity
            float yawOffset = (random.nextFloat() - 0.5f) * 2.0f * shakeIntensity;
            float rollOffset = (random.nextFloat() - 0.5f) * 2.0f * shakeIntensity;

            // Apply the offsets to the camera angles
            event.setPitch(event.getPitch() + pitchOffset); // Add shake to pitch
            event.setYaw(event.getYaw() + yawOffset);       // Add shake to yaw
            event.setRoll(event.getRoll() + rollOffset);    // Add shake to roll

            // Decrease the shake duration
            shakeDuration--;
        }
    }

}
