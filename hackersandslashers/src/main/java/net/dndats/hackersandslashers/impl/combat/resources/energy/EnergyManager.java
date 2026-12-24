package net.dndats.hackersandslashers.impl.combat.resources.energy;

import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@OnlyIn(Dist.CLIENT)
public class EnergyManager {

    private static long staggerStartTime = 0;
    private static long blinkStartTime = 0;

    private static boolean wasStaggeredLastTick = false;
    private static float currentEnergy = 10.0f;

    private static int currentEnergyRestorationDelay = 0;

    private static float currentAlpha = 0.0f;
    private static long lastActivityTime = 0;
    private static final long FADE_DELAY_MS = 5000;
    private static final float FADE_IN_SPEED = 0.2f;
    private static final float FADE_OUT_SPEED = 0.02f;

    private static final int MAX_ENERGY_RESTORATION_DELAY = 40;

    public static float getCurrentEnergy() {
        return currentEnergy;
    }

    private static void markActive() {
        lastActivityTime = System.currentTimeMillis();
    }

    public static void consumeEnergy(float amount) {
        if (amount > 0) markActive();

        currentEnergy = Math.max(0, currentEnergy - amount);
        currentEnergyRestorationDelay = EnergyHelper.getRegenDelayTicks();
    }

    public static void setClientEnergy(float value) {
        if (Math.abs(currentEnergy - value) > 0.01f) {
            markActive();
        }
        currentEnergy = value;
    }

    public static float calculateFadeAlpha() {
        Player player = Minecraft.getInstance().player;
        if (player == null) return 0f;

        long now = System.currentTimeMillis();
        float maxEnergy = EnergyHelper.getMaxEnergy();

        boolean isNotFull = currentEnergy < maxEnergy;
        boolean recentlyActive = (now - lastActivityTime) < FADE_DELAY_MS;
        boolean isStaggered = player.hasEffect(ModMobEffects.STAGGER);

        float targetAlpha;
        if (isNotFull || recentlyActive || isStaggered) {
            targetAlpha = 1.0f;
        } else {
            targetAlpha = 0.0f;
        }

        if (currentAlpha < targetAlpha) {
            currentAlpha = Math.min(targetAlpha, currentAlpha + FADE_IN_SPEED);
        } else if (currentAlpha > targetAlpha) {
            currentAlpha = Math.max(targetAlpha, currentAlpha - FADE_OUT_SPEED);
            if (currentAlpha < 0.005f && targetAlpha == 0.0f) {
                currentAlpha = 0.0f;
            }
        }

        return currentAlpha;
    }

    public static void restoreEnergy(ClientTickEvent.Pre event) {
        if (Minecraft.getInstance().isPaused() || !EnergyHelper.isEnergyEnabled()) return;
        Player player = Minecraft.getInstance().player;
        if (player == null) return;

        // TODO: restore energy while blocking

        if (currentEnergyRestorationDelay > 0) {
            currentEnergyRestorationDelay--;
            return;
        }

        float maxEnergy = EnergyHelper.getMaxEnergy();
        if (currentEnergy >= maxEnergy) return;
        float regen = EnergyHelper.calculateRegenPerTick(player);

        currentEnergy = Math.min(maxEnergy, currentEnergy + regen);
    }

    // For visual effects

    public static void updateStaggerTimer() {
        Player player = Minecraft.getInstance().player;
        if (player == null) return;

        boolean isStaggered = player.hasEffect(ModMobEffects.STAGGER);

        if (isStaggered && !wasStaggeredLastTick) {
            staggerStartTime = System.currentTimeMillis();
        }

        if (!isStaggered) {
            staggerStartTime = 0;
        }

        wasStaggeredLastTick = isStaggered;
    }

    public static long getStaggerStartTime() {
        return staggerStartTime;
    }

    public static void triggerBlink() {
        blinkStartTime = System.currentTimeMillis();
    }

    public static long getBlinkStartTime() {
        return blinkStartTime;
    }

}