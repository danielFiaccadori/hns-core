package net.dndats.hackersandslashers.utils;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Iterator;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class TickScheduler {

    /**
    This class is a scheduler, to provide a function to wait, in ticks.
    */

    private static final Queue<ScheduledTask> workQueue = new ConcurrentLinkedQueue<>();

    public static void schedule(Runnable action, int ticks) {
        if (action == null) return;
        if (ticks <= 0) {
            action.run();
            return;
        }
        workQueue.add(new ScheduledTask(action, ticks));
    }

    public static int getPendingTaskCount() {
        return workQueue.size();
    }

    public static void clear() {
        workQueue.clear();
    }

    /**
     * Processes pending server-scheduled tasks once per server tick.
     *
     * @param event NeoForge post server tick event.
     */
    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        Iterator<ScheduledTask> iterator = workQueue.iterator();
        while (iterator.hasNext()) {
            ScheduledTask task = iterator.next();
            task.decrementTicks();
            if (task.isReady()) {
                iterator.remove();
                try {
                    task.run();
                } catch (Exception e) {
                    HackersAndSlashers.LOGGER.error("Scheduled server script task failed: {}", e.getMessage(), e);
                }
            }
        }
    }

    private static class ScheduledTask {
        private final Runnable action;
        private int ticksRemaining;

        public ScheduledTask(Runnable action, int ticks) {
            this.action = action;
            this.ticksRemaining = ticks;
        }

        public void decrementTicks() {
            this.ticksRemaining--;
        }

        public boolean isReady() {
            return ticksRemaining <= 0;
        }

        public void run() {
            action.run();
        }
    }
}