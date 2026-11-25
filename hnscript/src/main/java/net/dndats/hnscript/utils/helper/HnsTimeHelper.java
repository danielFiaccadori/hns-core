package net.dndats.hnscript.utils.helper;

import net.dndats.hnscript.api.annotations.HnsContext;
import net.dndats.hnscript.api.annotations.HnsFunction;
import net.dndats.hnscript.api.annotations.HnsLibrary;
import net.dndats.hnscript.api.annotations.HnsParam;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Stateless helper centralizing world-tick timing queries, elapsed window checks,
 * and seconds-to-ticks conversions shared between Java callers and the HnScript {@code time} standard library.
 */
@HnsLibrary(value = "time", core = true)
public final class HnsTimeHelper {

    public static final double TICKS_PER_SECOND = 20.0;

    private HnsTimeHelper() {
    }

    /**
     * Returns the current monotonic game time in ticks for the given level, or {@code 0.0} if unavailable.
     */
    @HnsFunction("gameTime")
    public static double getGameTime(@HnsContext("level") @Nullable Level level) {
        return level != null ? (double) level.getGameTime() : 0.0;
    }

    /**
     * Checks whether more than {@code durationTicks} have elapsed since {@code sinceTick}
     * at the level's current {@link Level#getGameTime()}.
     */
    @HnsFunction("hasElapsed")
    public static boolean hasElapsed(
            @HnsContext("level") @Nullable Level level,
            @HnsParam("sinceTick") @Nullable Double sinceTick,
            @HnsParam(value = "durationTicks", defaultDouble = 0.0) double durationTicks
    ) {
        return hasElapsed(getGameTime(level), sinceTick, durationTicks);
    }

    /**
     * Pure tick comparison checking whether {@code (currentTick - sinceTick) > durationTicks}.
     * Returns {@code true} when {@code sinceTick} is {@code null}, non-finite, or negative.
     */
    public static boolean hasElapsed(double currentTick, @Nullable Double sinceTick, double durationTicks) {
        if (sinceTick == null || !Double.isFinite(sinceTick) || sinceTick < 0.0) {
            return true;
        }
        if (!Double.isFinite(currentTick)) {
            return true;
        }
        double safeDuration = Double.isFinite(durationTicks) ? Math.max(0.0, durationTicks) : 0.0;
        return (currentTick - sinceTick) > safeDuration;
    }

    /**
     * Converts a duration in seconds into Minecraft server ticks ({@code 20 ticks = 1 second}).
     */
    @HnsFunction("toTicks")
    public static double secondsToTicks(@HnsParam(value = "seconds", defaultDouble = 0.0) double seconds) {
        if (!Double.isFinite(seconds)) {
            return 0.0;
        }
        return seconds * TICKS_PER_SECOND;
    }
}
