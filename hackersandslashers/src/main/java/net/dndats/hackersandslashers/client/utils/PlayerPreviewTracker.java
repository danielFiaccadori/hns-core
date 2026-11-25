package net.dndats.hackersandslashers.client.utils;

import net.dndats.hackersandslashers.client.gui.PlayerInspectScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Utility helper tracking the dynamic bounding box of the 3D player entity preview
 * rendered across GUI screens (e.g. survival inventory, creative inventory, mod screens).
 */
public class PlayerPreviewTracker {

    private static int minX = 0;
    private static int minY = 0;
    private static int maxX = 0;
    private static int maxY = 0;
    private static Screen trackedScreen = null;
    private static long lastRenderTimestamp = 0;

    private static final long FRESHNESS_WINDOW_MS = 250;

    /**
     * Records the screen bounding box coordinates of the rendered player preview.
     *
     * @param x1     Left coordinate.
     * @param y1     Top coordinate.
     * @param x2     Right coordinate.
     * @param y2     Bottom coordinate.
     * @param screen The screen in which the entity is rendered.
     */
    public static void record(int x1, int y1, int x2, int y2, Screen screen) {
        if (screen == null) return;
        minX = Math.min(x1, x2);
        minY = Math.min(y1, y2);
        maxX = Math.max(x1, x2);
        maxY = Math.max(y1, y2);
        trackedScreen = screen;
        lastRenderTimestamp = System.currentTimeMillis();
    }

    /**
     * Checks if the mouse coordinates hover inside the tracked player preview area on the given screen.
     *
     * @param currentScreen The active screen.
     * @param mouseX        Mouse X position.
     * @param mouseY        Mouse Y position.
     * @return True if hovered and freshly rendered, false otherwise.
     */
    public static boolean isHovered(Screen currentScreen, double mouseX, double mouseY) {
        if (currentScreen == null || currentScreen != trackedScreen) {
            return false;
        }
        if (System.currentTimeMillis() - lastRenderTimestamp > FRESHNESS_WINDOW_MS) {
            return false;
        }
        return mouseX >= minX && mouseX <= maxX && mouseY >= minY && mouseY <= maxY;
    }

    /**
     * Handles screen mouse clicks, opening the PlayerInspectScreen if the player preview was clicked.
     *
     * @param screen Current screen.
     * @param mouseX Mouse X.
     * @param mouseY Mouse Y.
     * @return True if the click was consumed and the inspect screen was opened.
     */
    public static boolean handleScreenClick(Screen screen, double mouseX, double mouseY) {
        if (screen instanceof PlayerInspectScreen) {
            return false;
        }
        if (isHovered(screen, mouseX, mouseY)) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                if (screen instanceof AbstractContainerScreen<?> containerScreen && containerScreen.getMenu() != mc.player.inventoryMenu) {
                    ItemStack carried = containerScreen.getMenu().getCarried();
                    if (!carried.isEmpty()) {
                        containerScreen.getMenu().setCarried(ItemStack.EMPTY);
                        mc.player.inventoryMenu.setCarried(carried);
                    }
                }
                mc.setScreen(new PlayerInspectScreen(mc.player.inventoryMenu, mc.player.getInventory(), Component.translatable("gui.hackersandslashers.player_inspect"), screen));
                return true;
            }
        }
        return false;
    }

    /**
     * Clears tracked preview bounds.
     */
    public static void clear() {
        trackedScreen = null;
        lastRenderTimestamp = 0;
    }
}

