package net.dndats.hackersandslashers.client.gui;

import net.dndats.hackersandslashers.client.gui.InventoryTabButton.TabPlacement;
import net.dndats.hackersandslashers.client.gui.InventoryTabButton.TabStyle;
import net.dndats.hackersandslashers.common.setup.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Manages inventory and inspection tab injection and dynamic positioning across
 * {@link InventoryScreen}, {@link CreativeModeInventoryScreen}, and {@link PlayerInspectScreen}.
 */
public class InventoryTabManager {

    private static final int TAB_SPACING = 27;
    private static final int CREATIVE_BOTTOM_RIGHT_INSPECT_OFFSET_X = 142;

    private static final Component TAB_INVENTORY_LABEL = Component.translatable("gui.hackersandslashers.tab.inventory");
    private static final Component TAB_INSPECTION_LABEL = Component.translatable("gui.hackersandslashers.tab.inspection");

    private static WeakReference<Screen> trackedScreen = new WeakReference<>(null);
    private static final List<TrackedTab> activeTabs = new ArrayList<>();

    private record TrackedTab(InventoryTabButton button, int offsetX, int offsetY) {
    }

    /**
     * Initializes tabs for supported inventory screens during ScreenEvent.Init.Post.
     */
    public static void onScreenInit(Screen screen, Consumer<GuiEventListener> addWidget) {
        activeTabs.clear();
        trackedScreen = new WeakReference<>(screen);

        if (screen instanceof InventoryScreen inventoryScreen) {
            setupSurvivalTabs(inventoryScreen, addWidget);
        } else if (screen instanceof CreativeModeInventoryScreen creativeScreen) {
            setupCreativeTab(creativeScreen, addWidget);
        } else if (screen instanceof PlayerInspectScreen inspectScreen) {
            setupInspectTabs(inspectScreen, addWidget);
        }
    }

    /**
     * Updates dynamic tab positions and visibility before rendering (handles Recipe Book sliding).
     */
    public static void onScreenRenderPre(Screen screen) {
        if (trackedScreen.get() != screen || activeTabs.isEmpty()) {
            return;
        }
        if (!(screen instanceof AbstractContainerScreen<?> containerScreen)) {
            return;
        }

        int leftPos = containerScreen.getGuiLeft();
        int topPos = containerScreen.getGuiTop();
        boolean visible = true;

        if (screen instanceof InventoryScreen inventoryScreen) {
            visible = !(inventoryScreen.getRecipeBookComponent().isVisible() && inventoryScreen.width < 379);
        } else if (screen instanceof PlayerInspectScreen inspectScreen) {
            leftPos = inspectScreen.getMainPanelX();
            topPos = inspectScreen.getMainPanelY();
        }

        for (TrackedTab tracked : activeTabs) {
            tracked.button().visible = visible;
            tracked.button().setPosition(leftPos + tracked.offsetX(), topPos + tracked.offsetY());
        }
    }

    private static void setupSurvivalTabs(InventoryScreen screen, Consumer<GuiEventListener> addWidget) {
        int leftPos = screen.getGuiLeft();
        int topPos = screen.getGuiTop();
        int topTabOffsetY = -(InventoryTabButton.TAB_HEIGHT - InventoryTabButton.TAB_OVERLAP);

        ExternalTabSummary external = inspectExternalTopTabs(screen, leftPos, topPos);
        if (external.count() == 0) {
            registerTab(addWidget, leftPos, topPos, 0, topTabOffsetY,
                    TabStyle.VANILLA, TabPlacement.TOP, 0, true,
                    new ItemStack(Items.CRAFTING_TABLE), TAB_INVENTORY_LABEL, btn -> {});

            registerTab(addWidget, leftPos, topPos, TAB_SPACING, topTabOffsetY,
                    TabStyle.VANILLA, TabPlacement.TOP, 1, false,
                    createInspectionIcon(), TAB_INSPECTION_LABEL, btn -> openInspectScreen(screen));
        } else {
            int offsetX = Math.max(TAB_SPACING, external.rightmostLocalX() + 1);
            int spriteIndex = Math.min(6, external.count());
            registerTab(addWidget, leftPos, topPos, offsetX, topTabOffsetY,
                    TabStyle.VANILLA, TabPlacement.TOP, spriteIndex, false,
                    createInspectionIcon(), TAB_INSPECTION_LABEL, btn -> openInspectScreen(screen));
        }
    }

    private static void setupCreativeTab(CreativeModeInventoryScreen screen, Consumer<GuiEventListener> addWidget) {
        int leftPos = screen.getGuiLeft();
        int topPos = screen.getGuiTop();
        int bottomOffsetY = screen.getYSize() - InventoryTabButton.TAB_OVERLAP;

        registerTab(addWidget, leftPos, topPos, CREATIVE_BOTTOM_RIGHT_INSPECT_OFFSET_X, bottomOffsetY,
                TabStyle.VANILLA, TabPlacement.BOTTOM, 5, false,
                createInspectionIcon(), TAB_INSPECTION_LABEL, btn -> openInspectScreen(screen));
    }

    private static void setupInspectTabs(PlayerInspectScreen screen, Consumer<GuiEventListener> addWidget) {
        int leftPos = screen.getMainPanelX();
        int topPos = screen.getMainPanelY();
        int topTabOffsetY = -(InventoryTabButton.TAB_HEIGHT - InventoryTabButton.TAB_OVERLAP);

        ItemStack returnIcon = screen.getPreviousScreen() instanceof CreativeModeInventoryScreen
                ? new ItemStack(Items.CHEST)
                : new ItemStack(Items.CRAFTING_TABLE);

        registerTab(addWidget, leftPos, topPos, 0, topTabOffsetY,
                TabStyle.DARK, TabPlacement.TOP, 0, false,
                returnIcon, TAB_INVENTORY_LABEL, btn -> screen.returnToVanillaInventory());

        registerTab(addWidget, leftPos, topPos, TAB_SPACING, topTabOffsetY,
                TabStyle.DARK, TabPlacement.TOP, 1, true,
                createInspectionIcon(), TAB_INSPECTION_LABEL, btn -> {});
    }

    private static void registerTab(Consumer<GuiEventListener> addWidget, int leftPos, int topPos,
                                    int offsetX, int offsetY, TabStyle style, TabPlacement placement,
                                    int spriteIndex, boolean selected, ItemStack icon,
                                    Component title, InventoryTabButton.OnPress onPress) {
        InventoryTabButton button = new InventoryTabButton(
                leftPos + offsetX, topPos + offsetY,
                style, placement, spriteIndex, selected, icon, title, onPress
        );
        addWidget.accept(button);
        activeTabs.add(new TrackedTab(button, offsetX, offsetY));
    }

    private static void openInspectScreen(Screen sourceScreen) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        if (sourceScreen instanceof AbstractContainerScreen<?> containerScreen
                && containerScreen.getMenu() != mc.player.inventoryMenu) {
            ItemStack carried = containerScreen.getMenu().getCarried();
            if (!carried.isEmpty()) {
                containerScreen.getMenu().setCarried(ItemStack.EMPTY);
                mc.player.inventoryMenu.setCarried(carried);
            }
        }
        mc.setScreen(new PlayerInspectScreen(
                mc.player.inventoryMenu,
                mc.player.getInventory(),
                Component.translatable("gui.hackersandslashers.player_inspect"),
                sourceScreen
        ));
    }

    private static ItemStack createInspectionIcon() {
        return new ItemStack(ModItems.RUNE.get());
    }

    private static ExternalTabSummary inspectExternalTopTabs(InventoryScreen screen, int leftPos, int topPos) {
        int count = 0;
        int rightmostLocalX = -1;
        int minY = topPos - 34;
        int maxY = topPos - 14;

        for (GuiEventListener child : screen.children()) {
            if (child instanceof AbstractWidget widget && !(widget instanceof InventoryTabButton)) {
                int wx = widget.getX();
                int wy = widget.getY();
                if (widget.getWidth() >= 20 && widget.getHeight() >= 20
                        && wy >= minY && wy <= maxY
                        && wx >= leftPos - 4 && wx < leftPos + screen.getXSize()) {
                    count++;
                    rightmostLocalX = Math.max(rightmostLocalX, (wx + widget.getWidth()) - leftPos);
                }
            }
        }
        return new ExternalTabSummary(count, rightmostLocalX);
    }

    private record ExternalTabSummary(int count, int rightmostLocalX) {
    }
}
