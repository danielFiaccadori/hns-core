package net.dndats.hnscript.scripting.execution;

import org.jetbrains.annotations.Nullable;

import java.util.function.BiConsumer;

/**
 * Client-side delayed tick scheduling bridge registered by client startup code,
 * allowing {@code afterTicks} blocks in HnScript to execute safely on the client without server-only imports.
 */
public final class HnsClientSchedulerBridge {

    private static volatile @Nullable BiConsumer<Runnable, Integer> clientScheduler;

    private HnsClientSchedulerBridge() {
    }

    /**
     * Registers (or clears with {@code null}) the active client tick scheduler callback.
     */
    public static void register(@Nullable BiConsumer<Runnable, Integer> scheduler) {
        clientScheduler = scheduler;
    }

    /**
     * Schedules {@code task} to run after {@code ticks} client ticks if a client scheduler is registered.
     */
    public static void scheduleClientTicks(Runnable task, int ticks) {
        BiConsumer<Runnable, Integer> active = clientScheduler;
        if (active != null && task != null) {
            active.accept(task, ticks);
        }
    }
}
