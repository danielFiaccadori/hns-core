package net.dndats.hackersandslashers.impl.tooltips;

import net.dndats.hackersandslashers.datapacks.enums.WeaponHandedness;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

public class ClientHandednessTooltipComponent implements ClientTooltipComponent {

    private final WeaponHandedness handedness;
    private static final int ICON_SIZE = 7;

    public ClientHandednessTooltipComponent(HandednessTooltipComponent data) {
        this.handedness = data.handedness();
    }

    @Override
    public int getHeight() {
        return 10;
    }

    @Override
    public int getWidth(@NotNull Font font) {
        String text = getHandednessText();
        return ICON_SIZE + 2 + font.width(text);
    }

    @Override
    public void renderImage(@NotNull Font font, int x, int y, @NotNull GuiGraphics guiGraphics) {
        ResourceLocation texture = getTexture();
        guiGraphics.blit(texture, x, y, 0, 0, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);

        String text = getHandednessText();
        int color = getHandednessColor();
        float scale = 0.6f;

        float textX = x + ICON_SIZE + 2;
        float textY = y + 1;

        guiGraphics.pose().pushPose();

        guiGraphics.pose().translate(textX, textY, 0);

        guiGraphics.pose().scale(scale, scale, 1.0f);

        guiGraphics.drawString(font, text, 0, 0, color, true);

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
