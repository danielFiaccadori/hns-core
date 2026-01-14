package net.dndats.hackersandslashers.client.viewport;

import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.Random;

@OnlyIn(Dist.CLIENT)
public class CameraEffects {

    // --- Shake Variables ---
    private static int totalShakeDuration = 0;
    private static int activeShakeTicks = 0;
    private static float maxShakeIntensity = 0.0f;
    private static final Random random = new Random();

    // --- Dodge Variables ---
    private static int currentDodgeTick = 0;
    private static final float MAX_DODGE_DURATION = 5.0f;

    // --- Zoom Variables ---

    private static float currentZoomLevel = 0.0f;
    private static final float ZOOM_PER_HIT = 0.015f;
    private static final float MAX_ZOOM_CAP = 1f;
    private static final float RECOVERY_FACTOR = 0.8f;

    public static void onAttackTrigger() {
        currentZoomLevel += ZOOM_PER_HIT;
        currentZoomLevel = Math.min(currentZoomLevel, MAX_ZOOM_CAP);
    }

    public static void handleFovModifier(ComputeFovModifierEvent event) {
        if (currentZoomLevel > 0.01f) {
            float fov = event.getFovModifier();
            float newFov = fov - currentZoomLevel;

            event.setNewFovModifier(newFov);
        }
    }

    // ================= SHAKE LOGIC =================

    public static void triggerCameraShake(int durationTicks, float intensity) {
        if (activeShakeTicks > 0 && intensity < maxShakeIntensity) {
            return;
        }

        activeShakeTicks = durationTicks;
        totalShakeDuration = durationTicks;
        maxShakeIntensity = Math.min(intensity, 5.0f);
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        if (activeShakeTicks > 0) {
            activeShakeTicks--;
        }

        if (player != null) {
            if (PlayerHelper.isDodging(player)) {
                if (currentDodgeTick < MAX_DODGE_DURATION) {
                    currentDodgeTick++;
                }
            } else {
                currentDodgeTick = 0;
            }

            if (currentZoomLevel > 0.01f) {
                currentZoomLevel *= RECOVERY_FACTOR;
            } else {
                currentZoomLevel = 0f;
            }
        }
    }

    // ================= RENDER LOGIC =================

    public static void applyCameraShake(ViewportEvent.ComputeCameraAngles event) {
        if (activeShakeTicks > 0) {
            float progress = (float) activeShakeTicks / (float) totalShakeDuration;
            float currentPower = maxShakeIntensity * (progress * progress);

            float pitchNoise = (random.nextFloat() - 0.5f) * 2 * currentPower;
            float yawNoise   = (random.nextFloat() - 0.5f) * 2 * currentPower;
            float rollNoise  = (random.nextFloat() - 0.5f) * 2 * (currentPower * 0.3f);

            event.setPitch(event.getPitch() + pitchNoise);
            event.setYaw(event.getYaw() + yawNoise);
            event.setRoll(event.getRoll() + rollNoise);
        }
    }

    public static void applyDodgeBob(ViewportEvent.ComputeCameraAngles event, double partialTicks) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        if (player == null || mc.isPaused()) return;
        if (!mc.options.bobView().get()) return;

        if (currentDodgeTick > 0) {

            float preciseTick = currentDodgeTick + (float) partialTicks;
            float progress = Mth.clamp(preciseTick / MAX_DODGE_DURATION, 0.0f, 1.0f);

            float curve = 1.0F - Math.abs(2.0F * progress - 1.0F);

            float bobStrength = 2.5f;

            event.setPitch(event.getPitch() + (curve * bobStrength));
        }
    }
}
