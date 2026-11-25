package net.dndats.hackersandslashers.impl.tooltips;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

/**
 * Client-side tooltip component that renders text with matching horizontal margins
 * so it aligns perfectly with custom stat rows, weapon headers, and handedness badges.
 */
public class ClientCustomTextTooltipComponent implements ClientTooltipComponent {

    private static final int HORIZONTAL_MARGIN = 4;
    private final Component text;
    private final int extraVerticalPadding;

    public ClientCustomTextTooltipComponent(CustomTextTooltipComponent data) {
        this.text = data.text();
        this.extraVerticalPadding = data.extraVerticalPadding();
    }

    @Override
    public int getHeight() {
        if (text == null || text.getString().trim().isEmpty()) {
            return 4 + extraVerticalPadding;
        }
        return 10 + extraVerticalPadding;
    }

    @Override
    public int getWidth(@NotNull Font font) {
        if (text == null || text.getString().trim().isEmpty()) {
            return 0;
        }
        return HORIZONTAL_MARGIN + font.width(this.text) + HORIZONTAL_MARGIN;
    }

    @Override
    public void renderImage(@NotNull Font font, int x, int y, @NotNull GuiGraphics guiGraphics) {
        if (text != null && !text.getString().trim().isEmpty()) {
            guiGraphics.drawString(font, this.text, x + HORIZONTAL_MARGIN, y, 0xFFFFFF, true);
        }
    }
}
