package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.datapacks.MobBehaviorOverride;

import java.util.function.Function;

public class DatapackHelper {

    public static <T> T getOrDefault(MobBehaviorOverride override, Function<MobBehaviorOverride, T> valueGetter, T defaultValue) {
        if (override == null) {
            return defaultValue;
        }
        T value = valueGetter.apply(override);
        return value != null ? value : defaultValue;
    }

}
