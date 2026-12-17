package net.dndats.hackersandslashers.client.utils;

/**
 * Thread-local flag used to detect when the player model is being rendered
 * inside the inventory screen. Rendering is single-threaded (render thread),
 * so a simple static boolean is safe.
 *
 * <p>Set to {@code true} by {@code InventoryScreenMixin} before the entity
 * render call and {@code false} immediately after. Consumed by animation
 * modifiers to swap FP bones for TP bones during inventory preview.</p>
 */
public final class InventoryRenderFlag {

    private InventoryRenderFlag() {}

    public static boolean isRenderingInventory = false;
    public static boolean isRenderingInspection = false;
}
