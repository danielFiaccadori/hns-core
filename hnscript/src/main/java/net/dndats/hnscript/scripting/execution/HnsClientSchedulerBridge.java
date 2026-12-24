package net.dndats.hnscript.scripting.execution;

import org.jetbrains.annotations.Nullable;

import java.util.function.BiConsumer;

public final class HnsClientSchedulerBridge {

    private static volatile @Nullable BiConsumer<Runnable, Integer> clientScheduler;

    private HnsClientSchedulerBridge() {
    }

    public static void register(@Nullable BiConsumer<Runnable, Integer> scheduler) {
        clientScheduler = scheduler;
    }

    public static void scheduleClientTicks(Runnable task, int ticks) {
        BiConsumer<Runnable, Integer> active = clientScheduler;
        if (active != null && task != null) {
            active.accept(task, ticks);
        }
    }
}
