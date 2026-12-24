package net.dndats.hnscript.utils.helper;

import net.dndats.hnscript.api.annotations.HnsContext;
import net.dndats.hnscript.api.annotations.HnsFunction;
import net.dndats.hnscript.api.annotations.HnsLibrary;
import net.dndats.hnscript.api.annotations.HnsParam;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

@HnsLibrary(value = "time", core = true)
public final class HnsTimeHelper {

    public static final double TICKS_PER_SECOND = 20.0;

    private HnsTimeHelper() {
    }

    @HnsFunction("gameTime")
    public static double getGameTime(@HnsContext("level") @Nullable Level level) {
        return level != null ? (double) level.getGameTime() : 0.0;
    }

    @HnsFunction("hasElapsed")
    public static boolean hasElapsed(
            @HnsContext("level") @Nullable Level level,
            @HnsParam("sinceTick") @Nullable Double sinceTick,
            @HnsParam(value = "durationTicks", defaultDouble = 0.0) double durationTicks
    ) {
        return hasElapsed(getGameTime(level), sinceTick, durationTicks);
    }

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

    @HnsFunction("toTicks")
    public static double secondsToTicks(@HnsParam(value = "seconds", defaultDouble = 0.0) double seconds) {
        if (!Double.isFinite(seconds)) {
            return 0.0;
        }
        return seconds * TICKS_PER_SECOND;
    }
}
