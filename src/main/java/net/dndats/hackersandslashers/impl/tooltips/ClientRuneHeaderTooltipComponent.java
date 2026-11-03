package net.dndats.hackersandslashers.impl.tooltips;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

/**
 * Client-side tooltip component that renders a rune header with centered title using the
 * quinquefive font, flanked by symmetrical decorator flourishes (the right one mirrored horizontally).
 */
public class ClientRuneHeaderTooltipComponent implements ClientTooltipComponent {

    private static final int ICON_SIZE = 16;
    private static final int ICON_GAP = 6;
    private static final int HORIZONTAL_MARGIN = 4;

    private final Component title;
    private final ResourceLocation decoratorTexture;
    private final int color;
    private final int minTooltipWidth;

    public ClientRuneHeaderTooltipComponent(RuneHeaderTooltipComponent data) {
        this.title = data.title();
        this.decoratorTexture = data.decoratorTexture();
        this.color = data.color();
        this.minTooltipWidth = data.minTooltipWidth();
    }

    @Override
    public int getHeight() {
        return 18;
    }

    private int getHeaderContentWidth(@NotNull Font font) {
        Component styledTitle = this.title.copy().withStyle(style -> style.withFont(ClientHandednessTooltipComponent.QUINQUEFIVE_FONT));
        int titleWidth = font.width(styledTitle);

        if (this.decoratorTexture != null) {
            return ICON_SIZE + ICON_GAP + titleWidth + ICON_GAP + ICON_SIZE;
        }
        return titleWidth;
    }

    @Override
    public int getWidth(@NotNull Font font) {
        int ownWidth = HORIZONTAL_MARGIN + getHeaderContentWidth(font) + HORIZONTAL_MARGIN;
        return Math.max(ownWidth, this.minTooltipWidth);
    }

    @Override
    public void renderImage(@NotNull Font font, int x, int y, @NotNull GuiGraphics guiGraphics) {
        Component styledTitle = this.title.copy().withStyle(style -> style.withFont(ClientHandednessTooltipComponent.QUINQUEFIVE_FONT));
        int titleWidth = font.width(styledTitle);
        int componentHeight = getHeight();
        int totalWidth = getWidth(font);
        int contentWidth = getHeaderContentWidth(font);

        int startX = x + (totalWidth - contentWidth) / 2;
        int titleY = y + (componentHeight - font.lineHeight) / 2;
        int textColor = this.color != 0 ? this.color : 0xFFFFFFFF;

        if (this.decoratorTexture != null) {
            int leftX = startX;
            int iconY = y + (componentHeight - ICON_SIZE) / 2;

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();

            // 1. Render left decorator icon (normal orientation)
            guiGraphics.blit(this.decoratorTexture, leftX, iconY, ICON_SIZE, ICON_SIZE, 0, 0, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);

            // 2. Render right decorator icon (mirrored horizontally via negative uWidth to avoid backface culling)
            int titleX = leftX + ICON_SIZE + ICON_GAP;
            int rightX = titleX + titleWidth + ICON_GAP;
            guiGraphics.blit(this.decoratorTexture, rightX, iconY, ICON_SIZE, ICON_SIZE, ICON_SIZE, 0, -ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);

            RenderSystem.disableBlend();

            // 3. Render centered title
            guiGraphics.drawString(font, styledTitle, titleX, titleY, textColor, true);
        } else {
            guiGraphics.drawString(font, styledTitle, startX, titleY, textColor, true);
        }
    }
}
