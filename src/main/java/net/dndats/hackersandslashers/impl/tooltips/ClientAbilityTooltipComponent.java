package net.dndats.hackersandslashers.impl.tooltips;

import com.mojang.blaze3d.systems.RenderSystem;
import net.dndats.hackersandslashers.client.utils.DynamicTextureManager;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Client-side tooltip component that renders an ability icon on the left, flanked by the
 * ability title in bold pixeloid font and its multi-line description in standard pixeloid font.
 */
public class ClientAbilityTooltipComponent implements ClientTooltipComponent {

    private static final int HORIZONTAL_MARGIN = 4;
    private static final int ICON_SIZE = 16;
    private static final int ICON_GAP = 5;

    private final String iconSource;
    private final Component title;
    private final List<Component> descriptionLines = new ArrayList<>();
    private ResourceLocation cachedTexture = null;

    /**
     * Constructs the client-side ability tooltip component from data record.
     *
     * @param data The data record containing icon, title, and description.
     */
    public ClientAbilityTooltipComponent(AbilityTooltipComponent data) {
        this.iconSource = data.iconSource();

        if (data.title() != null && !data.title().isBlank()) {
            this.title = Component.literal(data.title().replace('&', '§'))
                    .withStyle(style -> style.withFont(ClientStatTooltipComponent.PIXELOID_BOLD_FONT));
        } else {
            this.title = null;
        }

        if (data.description() != null && !data.description().isBlank()) {
            for (String line : data.description().split("\n")) {
                this.descriptionLines.add(Component.literal(line.replace('&', '§'))
                        .withStyle(style -> style.withFont(ClientStatTooltipComponent.PIXELOID_NORMAL_FONT)));
            }
        }
    }

    /**
     * Resolves and caches the icon ResourceLocation using DynamicTextureManager.
     *
     * @return Resolved ResourceLocation or null if source is absent.
     */
    private ResourceLocation resolveIcon() {
        if (this.cachedTexture != null) {
            return this.cachedTexture;
        }
        if (this.iconSource != null && !this.iconSource.isBlank()) {
            String identifier = "tooltip_ability_" + Math.abs(this.iconSource.hashCode());
            this.cachedTexture = DynamicTextureManager.resolveOrRegister(identifier, this.iconSource);
        }
        return this.cachedTexture;
    }

    @Override
    public int getHeight() {
        int textLinesCount = (this.title != null ? 1 : 0) + this.descriptionLines.size();
        int totalTextHeight = textLinesCount * 10;
        int minIconHeight = (this.iconSource != null && !this.iconSource.isBlank()) ? ICON_SIZE + 2 : 0;
        return Math.max(minIconHeight, totalTextHeight) + 2;
    }

    @Override
    public int getWidth(@NotNull Font font) {
        int maxTextWidth = 0;
        if (this.title != null) {
            maxTextWidth = Math.max(maxTextWidth, font.width(this.title));
        }
        for (Component line : this.descriptionLines) {
            maxTextWidth = Math.max(maxTextWidth, font.width(line));
        }

        int iconWidth = (this.iconSource != null && !this.iconSource.isBlank()) ? ICON_SIZE + ICON_GAP : 0;
        return HORIZONTAL_MARGIN + iconWidth + maxTextWidth + HORIZONTAL_MARGIN;
    }

    @Override
    public void renderImage(@NotNull Font font, int x, int y, @NotNull GuiGraphics guiGraphics) {
        ResourceLocation iconLoc = resolveIcon();
        int textStartX = x + HORIZONTAL_MARGIN;

        if (iconLoc != null) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            guiGraphics.blit(iconLoc, textStartX, y + 1, 0, 0, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);
            RenderSystem.disableBlend();
            textStartX += ICON_SIZE + ICON_GAP;
        }

        int currentY = y + 1;
        if (this.title != null) {
            guiGraphics.drawString(font, this.title, textStartX, currentY, 0xFFFFFFFF, true);
            currentY += 10;
        }

        for (Component line : this.descriptionLines) {
            guiGraphics.drawString(font, line, textStartX, currentY, 0xFFFFFFFF, true);
            currentY += 10;
        }
    }
}

