package net.dndats.hackersandslashers.impl.tooltips;

import com.mojang.blaze3d.systems.RenderSystem;
import net.dndats.hackersandslashers.datapacks.enums.WeaponHandedness;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import net.minecraft.network.chat.Component;


public class ClientHandednessTooltipComponent implements ClientTooltipComponent {

    private final WeaponHandedness handedness;
    private static final int ICON_SIZE = 9;
    private static final int HORIZONTAL_MARGIN = 4;

    public static final ResourceLocation QUINQUEFIVE_FONT = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "quinquefive");

    public ClientHandednessTooltipComponent(HandednessTooltipComponent data) {
        this.handedness = data.handedness();
    }

    @Override
    public int getHeight() {
        return 10; // Keep the same line-height for handedness as requested
    }

    @Override
    public int getWidth(@NotNull Font font) {
        String text = getHandednessText();
        Component styledText = Component.literal(text)
                .withStyle(style -> style.withFont(QUINQUEFIVE_FONT));
        // text scale is 0.6f
        return HORIZONTAL_MARGIN + ICON_SIZE + 2 + (int) (font.width(styledText) * 0.6f) + HORIZONTAL_MARGIN;
    }

    @Override
    public void renderImage(@NotNull Font font, int x, int y, @NotNull GuiGraphics guiGraphics) {
        int renderX = x + HORIZONTAL_MARGIN;
        ResourceLocation texture = getTexture();
        // Center the 9x9 icon vertically inside the 10-pixel height
        float centeredY = y + (this.getHeight() - ICON_SIZE) / 2f;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        guiGraphics.blit(texture, renderX, (int) centeredY, 0, 0, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);
        RenderSystem.disableBlend();

        Component styledText = Component.literal(getHandednessText())
                .withStyle(style -> style.withFont(QUINQUEFIVE_FONT).withColor(getHandednessColor()));
        float scale = 0.6f;

        float textX = renderX + ICON_SIZE + 2;
        // Align text vertically centered in the 10-pixel space
        float textY = centeredY + (ICON_SIZE / 2f) - (font.lineHeight * scale / 2f);

        guiGraphics.pose().pushPose();

        guiGraphics.pose().translate(textX, textY, 0);

        guiGraphics.pose().scale(scale, scale, 1.0f);

        guiGraphics.drawString(font, styledText, 0, 0, 0xFFFFFF, true);

        guiGraphics.pose().popPose();
    }

    private String getHandednessText() {
        return handedness == WeaponHandedness.TWO_HANDED ? "TWO-HANDED" : "ONE-HANDED";
    }

    private int getHandednessColor() {
        return 0xAAAAAA;
    }

    private ResourceLocation getTexture() {
        String name = handedness == WeaponHandedness.TWO_HANDED ? "two_handed" : "one_handed";
        return ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/icons/" + name + ".png");
    }
}
