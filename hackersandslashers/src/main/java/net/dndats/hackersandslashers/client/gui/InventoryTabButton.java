package net.dndats.hackersandslashers.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * Reusable inventory tab widget supporting both vanilla creative-style tab sprites
 * and dark arcane tabs matching {@link PlayerInspectScreen}.
 */
public class InventoryTabButton extends Button {

    public static final int TAB_WIDTH = 26;
    public static final int TAB_HEIGHT = 32;
    public static final int TAB_OVERLAP = 4;

    private static final ResourceLocation[] VANILLA_TOP_UNSELECTED = new ResourceLocation[]{
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_top_unselected_1"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_top_unselected_2"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_top_unselected_3"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_top_unselected_4"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_top_unselected_5"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_top_unselected_6"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_top_unselected_7")
    };

    private static final ResourceLocation[] VANILLA_TOP_SELECTED = new ResourceLocation[]{
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_top_selected_1"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_top_selected_2"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_top_selected_3"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_top_selected_4"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_top_selected_5"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_top_selected_6"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_top_selected_7")
    };

    private static final ResourceLocation[] VANILLA_BOTTOM_UNSELECTED = new ResourceLocation[]{
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_bottom_unselected_1"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_bottom_unselected_2"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_bottom_unselected_3"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_bottom_unselected_4"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_bottom_unselected_5"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_bottom_unselected_6"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_bottom_unselected_7")
    };

    private static final ResourceLocation[] VANILLA_BOTTOM_SELECTED = new ResourceLocation[]{
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_bottom_selected_1"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_bottom_selected_2"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_bottom_selected_3"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_bottom_selected_4"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_bottom_selected_5"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_bottom_selected_6"),
            ResourceLocation.withDefaultNamespace("container/creative_inventory/tab_bottom_selected_7")
    };

    public enum TabStyle {
        VANILLA,
        DARK
    }

    public enum TabPlacement {
        TOP,
        BOTTOM
    }

    private final TabStyle style;
    private final TabPlacement placement;
    private final int spriteIndex;
    private final boolean selected;
    private final ItemStack icon;

    public InventoryTabButton(int x, int y, TabStyle style, TabPlacement placement, int spriteIndex,
                              boolean selected, ItemStack icon, Component title, OnPress onPress) {
        super(x, y, TAB_WIDTH, TAB_HEIGHT, title, onPress, DEFAULT_NARRATION);
        this.style = style;
        this.placement = placement;
        this.spriteIndex = Mth.clamp(spriteIndex, 0, VANILLA_TOP_SELECTED.length - 1);
        this.selected = selected;
        this.icon = icon;
        this.setTooltip(Tooltip.create(title));
    }

    @Override
    public void onPress() {
        if (!this.selected) {
            super.onPress();
        }
    }

    @Override
    public void playDownSound(@NotNull SoundManager handler) {
        if (!this.selected) {
            super.playDownSound(handler);
        }
    }

    @Override
    protected boolean clicked(double mouseX, double mouseY) {
        if (!this.active || !this.visible) {
            return false;
        }
        return isWithinTabHitbox(mouseX, mouseY);
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return this.active && this.visible && isWithinTabHitbox(mouseX, mouseY);
    }

    private boolean isWithinTabHitbox(double mouseX, double mouseY) {
        int x = this.getX();
        int y = this.getY();
        int minY = (!this.selected && this.placement == TabPlacement.BOTTOM) ? y + TAB_OVERLAP : y;
        int maxY = (!this.selected && this.placement == TabPlacement.TOP) ? y + TAB_HEIGHT - TAB_OVERLAP : y + TAB_HEIGHT;
        return mouseX >= x && mouseX < x + TAB_WIDTH && mouseY >= minY && mouseY < maxY;
    }

    @Override
    protected void renderWidget(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        int x = this.getX();
        int y = this.getY();

        if (!this.selected) {
            if (this.placement == TabPlacement.TOP) {
                guiGraphics.enableScissor(x, y, x + TAB_WIDTH, y + TAB_HEIGHT - TAB_OVERLAP);
            } else {
                guiGraphics.enableScissor(x, y + TAB_OVERLAP, x + TAB_WIDTH, y + TAB_HEIGHT);
            }
        }

        if (this.style == TabStyle.VANILLA) {
            renderVanillaBackground(guiGraphics, x, y);
        } else {
            renderDarkBackground(guiGraphics, x, y);
        }

        if (!this.selected) {
            guiGraphics.disableScissor();
        }

        int iconX = x + 5;
        int iconY = y + 8 + (this.placement == TabPlacement.TOP ? 1 : -1);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, 0.0F, 100.0F);
        guiGraphics.renderItem(this.icon, iconX, iconY);
        guiGraphics.pose().popPose();
    }

    private void renderVanillaBackground(GuiGraphics guiGraphics, int x, int y) {
        ResourceLocation sprite;
        if (this.placement == TabPlacement.TOP) {
            sprite = this.selected ? VANILLA_TOP_SELECTED[this.spriteIndex] : VANILLA_TOP_UNSELECTED[this.spriteIndex];
        } else {
            sprite = this.selected ? VANILLA_BOTTOM_SELECTED[this.spriteIndex] : VANILLA_BOTTOM_UNSELECTED[this.spriteIndex];
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        guiGraphics.blitSprite(sprite, x, y, TAB_WIDTH, TAB_HEIGHT);
        RenderSystem.disableBlend();
    }

    /**
     * Renders a top tab matching the slate-stone palette of player_inspection_backgrond.
     */
    private void renderDarkBackground(GuiGraphics guiGraphics, int x, int y) {
        int topOffset = this.selected ? 0 : 2;
        int topY = y + topOffset;
        int panelTopY = y + TAB_HEIGHT - TAB_OVERLAP;

        int outerBorder = 0xFF000000;
        int trimColor = this.selected
                ? 0xFF919191
                : (this.isHovered() ? 0xFF707070 : 0xFF565656);
        int fillColor = this.selected
                ? 0xFF464646
                : (this.isHovered() ? 0xFF363636 : 0xFF2B2B2B);

        // Rounded top cap
        guiGraphics.fill(x + 2, topY, x + TAB_WIDTH - 2, topY + 1, outerBorder);
        guiGraphics.fill(x + 1, topY + 1, x + 2, topY + 2, outerBorder);
        guiGraphics.fill(x + TAB_WIDTH - 2, topY + 1, x + TAB_WIDTH - 1, topY + 2, outerBorder);
        guiGraphics.fill(x + 2, topY + 1, x + TAB_WIDTH - 2, topY + 2, trimColor);

        // Outer black side borders stop at the panel's black top border
        int sideBorderBottom = this.selected ? panelTopY + 1 : y + TAB_HEIGHT;
        guiGraphics.fill(x, topY + 2, x + 1, sideBorderBottom, outerBorder);
        guiGraphics.fill(x + TAB_WIDTH - 1, topY + 2, x + TAB_WIDTH, sideBorderBottom, outerBorder);

        // 2px bevel trim turns smoothly into the panel's 2px bevel without poking into the interior
        int trimBottom = this.selected ? panelTopY + 3 : y + TAB_HEIGHT;
        guiGraphics.fill(x + 1, topY + 2, x + 3, trimBottom, trimColor);
        guiGraphics.fill(x + TAB_WIDTH - 3, topY + 2, x + TAB_WIDTH - 1, trimBottom, trimColor);

        // Interior stone fill bridges seamlessly into the panel interior
        int fillBottom = this.selected ? panelTopY + 4 : y + TAB_HEIGHT;
        guiGraphics.fill(x + 3, topY + 2, x + TAB_WIDTH - 3, topY + 3, trimColor);
        guiGraphics.fill(x + 3, topY + 3, x + TAB_WIDTH - 3, fillBottom, fillColor);
    }
}
