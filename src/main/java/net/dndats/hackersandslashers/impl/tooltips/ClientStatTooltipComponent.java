package net.dndats.hackersandslashers.impl.tooltips;

import com.mojang.blaze3d.systems.RenderSystem;
import net.dndats.hackersandslashers.common.data.SoulWeaponData;
import net.dndats.hackersandslashers.common.setup.ModDataComponents;
import net.dndats.hackersandslashers.impl.manager.DamageManager;
import net.dndats.hackersandslashers.impl.manager.stats.CriticalStats;
import net.dndats.hackersandslashers.impl.manager.stats.PiercingStats;
import net.dndats.hackersandslashers.impl.manager.stats.WeightStats;
import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class ClientStatTooltipComponent implements ClientTooltipComponent {

    private static final int ICON_SIZE = 9;
    private static final int PADDING = 1;
    private static final int VERTICAL_PADDING = 1; // Reduced from 4 to make the lines closer
    private static final int HORIZONTAL_MARGIN = 4;
    private final float textScale = 0.75f;

    public static final ResourceLocation PIXELOID_NORMAL_FONT = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "pixeloidsans");
    public static final ResourceLocation PIXELOID_BOLD_FONT = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "pixeloidsansbold");

    private final List<TooltipElement> elements;

    public ClientStatTooltipComponent(StatTooltipComponent dataComponent) {
        this.elements = dataComponent.elements();
    }

    @Override
    public int getHeight() {
        return ICON_SIZE + VERTICAL_PADDING;
    }

    @Override
    public int getWidth(@NotNull Font font) {
        int totalWidth = 0;
        for (TooltipElement element : this.elements) {
            if (element instanceof TooltipElement.ImageElement img) {
                totalWidth += img.width();
            } else if (element instanceof TooltipElement.TextElement txt) {
                totalWidth += (int) (font.width(txt.text()) * this.textScale);
            }
            totalWidth += PADDING;
        }
        return totalWidth > 0 ? HORIZONTAL_MARGIN + totalWidth - PADDING + HORIZONTAL_MARGIN : 0;
    }

    @Override
    public void renderImage(@NotNull Font font, int x, int y, @NotNull GuiGraphics guiGraphics) {
        int currentX = x + HORIZONTAL_MARGIN;

        for (TooltipElement element : this.elements) {
            if (element instanceof TooltipElement.ImageElement img) {
                float centeredY = y + (this.getHeight() - img.height()) / 2f;
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                guiGraphics.blit(img.texture(), currentX, (int)centeredY, 0, 0, img.width(), img.height(), img.width(), img.height());
                RenderSystem.disableBlend();
                currentX += img.width() + PADDING;
            } else if (element instanceof TooltipElement.TextElement txt) {
                Component styledText = txt.text();

                guiGraphics.pose().pushPose();

                // Compute centered Y dynamically using the standard line height and text scale
                float centeredY = y + (this.getHeight() - ICON_SIZE) / 2f;
                float yOffsetText = centeredY + (ICON_SIZE / 2f) - (font.lineHeight * this.textScale / 2f);

                guiGraphics.pose().translate(currentX, yOffsetText, 0);
                guiGraphics.pose().scale(this.textScale, this.textScale, 1.0f);

                guiGraphics.drawString(font, styledText, 0, 0, -1, false);

                guiGraphics.pose().popPose();

                currentX += (int) (font.width(styledText) * this.textScale) + PADDING;
            }
        }
    }
}