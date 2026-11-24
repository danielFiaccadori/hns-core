package net.dndats.hackersandslashers.utils.helper;

import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Stateless helper centralizing world-tick timing queries, elapsed window checks,
 * and seconds-to-ticks conversions used by combat systems and HnScript standard libraries.
 */
public final class TimeHelper {

    public static final double TICKS_PER_SECOND = 20.0;

    private TimeHelper() {
    }

    /**
     * Returns the current monotonic game time in ticks for the given level, or {@code 0.0} if unavailable.
     *
     * @param level Active level instance.
     * @return Current world tick count as a {@code double}.
     */
    public static double getGameTime(@Nullable Level level) {
        return level != null ? (double) level.getGameTime() : 0.0;
    }

    /**
     * Checks whether more than {@code durationTicks} have elapsed since {@code sinceTick}
     * at the level's current {@link Level#getGameTime()}.
     * Returns {@code true} when {@code sinceTick} is {@code null} or negative (uninitialized timestamp).
     *
     * @param level         Active level instance.
     * @param sinceTick     Previously recorded tick timestamp, or {@code null}/{@code < 0} if unset.
     * @param durationTicks Window length in ticks.
     * @return {@code true} if the window has elapsed or was never initialized.
     */
    public static boolean hasElapsed(@Nullable Level level, @Nullable Double sinceTick, double durationTicks) {
        return hasElapsed(getGameTime(level), sinceTick, durationTicks);
    }

    /**
     * Pure tick comparison checking whether {@code (currentTick - sinceTick) > durationTicks}.
     * Returns {@code true} when {@code sinceTick} is {@code null}, non-finite, or negative.
     *
     * @param currentTick   Current tick timestamp.
     * @param sinceTick     Previously recorded tick timestamp, or {@code null}/{@code < 0} if unset.
     * @param durationTicks Window length in ticks.
     * @return {@code true} if the window has elapsed or was never initialized.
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
     *
     * @param seconds Duration in seconds.
     * @return Equivalent tick count, or {@code 0.0} if non-finite.
     */
    public static double secondsToTicks(double seconds) {
        if (!Double.isFinite(seconds)) {
            return 0.0;
        }
        return seconds * TICKS_PER_SECOND;
    }
}
