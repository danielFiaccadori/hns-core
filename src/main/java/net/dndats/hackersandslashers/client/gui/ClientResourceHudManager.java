package net.dndats.hackersandslashers.client.gui;

import net.dndats.hackersandslashers.scripting.components.ResourceHudConfig;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side manager tracking per-resource activity timestamps and smooth fade-in / fade-out
 * alpha transitions for data-driven resource HUD bars.
 */
@OnlyIn(Dist.CLIENT)
public final class ClientResourceHudManager {

    private static final float FADE_IN_SPEED = 0.2f;
    private static final float FADE_OUT_SPEED = 0.02f;

    private static final class ResourceVisualState {
        double lastValue = Double.NaN;
        long lastActivityTimeMs = 0L;
        float currentAlpha = 0.0f;
    }

    private static final Map<ResourceLocation, ResourceVisualState> STATES = new ConcurrentHashMap<>();

    private ClientResourceHudManager() {
    }

    /**
     * Advances and returns the display alpha ({@code 0.0 .. 1.0}) for a resource HUD element.
     */
    public static float updateAndGetAlpha(
            ResourceLocation id,
            double current,
            double max,
            ResourceHudConfig cfg,
            boolean forceVisible
    ) {
        if (id == null || cfg == null) {
            return 0.0f;
        }
        ResourceVisualState state = STATES.computeIfAbsent(id, k -> new ResourceVisualState());
        long now = System.currentTimeMillis();

        if (Double.isNaN(state.lastValue) || Math.abs(state.lastValue - current) > 0.01) {
            if (!Double.isNaN(state.lastValue)) {
                state.lastActivityTimeMs = now;
            }
            state.lastValue = current;
        }

        boolean isNotFull = max > 0.0 && current < max - 0.005;
        boolean recentlyActive = (now - state.lastActivityTimeMs) < cfg.fadeOutDelayMs();
        float targetAlpha = (forceVisible || isNotFull || recentlyActive) ? 1.0f : 0.0f;

        if (state.currentAlpha < targetAlpha) {
            state.currentAlpha = Math.min(targetAlpha, state.currentAlpha + FADE_IN_SPEED);
        } else if (state.currentAlpha > targetAlpha) {
            state.currentAlpha = Math.max(targetAlpha, state.currentAlpha - FADE_OUT_SPEED);
            if (state.currentAlpha < 0.005f && targetAlpha == 0.0f) {
                state.currentAlpha = 0.0f;
            }
        }
        return state.currentAlpha;
    }

    /**
     * Marks a resource as recently active so its bar fades in cleanly.
     */
    public static void markActive(ResourceLocation id) {
        if (id != null) {
            STATES.computeIfAbsent(id, k -> new ResourceVisualState()).lastActivityTimeMs = System.currentTimeMillis();
        }
    }

    public static void clear() {
        STATES.clear();
    }
}
