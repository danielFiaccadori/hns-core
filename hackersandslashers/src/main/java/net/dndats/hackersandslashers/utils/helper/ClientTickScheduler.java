package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.Iterator;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.BooleanSupplier;

@OnlyIn(Dist.CLIENT)
@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class ClientTickScheduler {

    /**
     This class is a scheduler, to provide a function to wait, in ticks (client side).
     */

    private static final Queue<ScheduledTask> workQueue = new ConcurrentLinkedQueue<>();

    public static void schedule(Runnable action, int ticks) {
        if (Minecraft.getInstance().level == null) return;
        workQueue.add(new ScheduledTask(action, ticks));
    }

    public static void scheduleIf(Runnable action, int ticks, BooleanSupplier condition) {
        if (Minecraft.getInstance().level == null) return;
        workQueue.add(new ScheduledTask(() -> {
            if (condition.getAsBoolean()) action.run();
        }, ticks));
    }

    /**
     * Processes pending client-scheduled tasks once per client tick.
     *
     * @param event NeoForge pre client tick event.
     */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        if (Minecraft.getInstance().level == null) {
            workQueue.clear();
            return;
        }
        Iterator<ScheduledTask> it = workQueue.iterator();
        while (it.hasNext()) {
            ScheduledTask task = it.next();
            task.ticksRemaining--;
            if (task.ticksRemaining <= 0) {
                it.remove();
                try {
                    task.action.run();
                } catch (Exception e) {
                    HackersAndSlashers.LOGGER.error("Scheduled client script task failed: {}", e.getMessage(), e);
                }
            }
        }
    }

    private static class ScheduledTask {
        final Runnable action;
        int ticksRemaining;
        ScheduledTask(Runnable action, int ticks) {
            this.action = action;
            this.ticksRemaining = Math.max(0, ticks);
        }
    }
}
